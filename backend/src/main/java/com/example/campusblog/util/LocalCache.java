package com.example.campusblog.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

/**
 * 本地 TTL 缓存（v2.2.0）：无新依赖的轻量实现，替代 Caffeine/Redis 适配 Render 免费档单实例。
 *
 * <p>设计要点：
 * <ul>
 *   <li>按命名空间隔离（article-hot / category / tag / tag-cloud / video-hot /
 *       video-related / search-hot），写操作整命名空间失效，简单可靠。</li>
 *   <li>防污染：缓存里只存 Jackson 序列化后的 JSON 字符串，命中时反序列化出全新副本，
 *       调用方对返回对象（实体字段、List、Map）的任何修改都不会污染缓存；
 *       同理加载结果先序列化再反序列化返回，加载方手里的原对象也不会被后续修改影响缓存。</li>
 *   <li>防爆：每命名空间条目上限 {@link #MAX_ENTRIES_PER_NAMESPACE}，超限先清过期条目，
 *       仍超限则淘汰最早过期（近似最旧）的条目；过期条目在访问/写入时机会式清理，
 *       不起后台线程（省内存、避免免费档休眠唤醒后的线程问题）。</li>
 *   <li>防击穿：同一命名空间的缓存未命中加载串行化（ReentrantLock），热点 key 过期瞬间
 *       不会并发打 DB；命中路径无锁。不同命名空间互不阻塞。</li>
 *   <li>null 结果不缓存（如视频不存在），避免把失败结果钉住一个 TTL。</li>
 *   <li>只缓存无 userId 个性化状态的公共结果；带 liked/favorited/subscribed 的结果禁止入缓存。</li>
 * </ul>
 * 单实例本地缓存：多实例部署时各实例独立失效，TTL 内可能不一致（当前 Render 单实例可接受）。
 */
@Component
public class LocalCache {

    private static final Logger log = LoggerFactory.getLogger(LocalCache.class);

    // 命名空间常量（失效时按这些名字整组清理）
    public static final String NS_ARTICLE_HOT = "article-hot";
    /** 文章列表公共结果（v3.1.0 性能：列表 30s 缓存，写操作失效） */
    public static final String NS_ARTICLE_LIST = "article-list";
    public static final String NS_CATEGORY = "category";
    public static final String NS_TAG = "tag";
    public static final String NS_TAG_CLOUD = "tag-cloud";
    public static final String NS_VIDEO_HOT = "video-hot";
    public static final String NS_VIDEO_RELATED = "video-related";
    public static final String NS_SEARCH_HOT = "search-hot";
    /** 搜索中心公共结果（无 userId 时，v2.5.0） */
    public static final String NS_SEARCH = "search-result";
    /** 游客推荐（无 userId 冷启动结果，v2.5.0） */
    public static final String NS_RECOMMEND = "recommend-guest";
    /** 智能摘要/情感（按文章 id，v2.5.0） */
    public static final String NS_SMART = "smart-article";

    /** 每命名空间最大条目数：热点接口 key 空间很小（limit/分类/视频 id），512 足够且内存可控 */
    static final int MAX_ENTRIES_PER_NAMESPACE = 512;

    private record Entry(String json, long expireAtMillis) {
        boolean expired(long now) {
            return now >= expireAtMillis;
        }
    }

    private final ObjectMapper objectMapper;
    private final ConcurrentHashMap<String, ConcurrentHashMap<String, Entry>> namespaces =
            new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, ReentrantLock> loadLocks = new ConcurrentHashMap<>();

    public LocalCache(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 取缓存，未命中/过期则调用 loader 加载并写入。
     *
     * @param namespace  命名空间（失效粒度）
     * @param key        命名空间内 key（只含公共参数，禁止拼 userId 等个性化维度）
     * @param ttlSeconds 存活秒数（建议 30~120）
     * @param type       反序列化目标类型（保证每次返回全新副本）
     * @param loader     未命中时的数据加载（查 DB）
     * @return 数据副本；loader 返回 null 时原样返回 null 且不缓存
     */
    public <T> T getOrLoad(String namespace, String key, long ttlSeconds,
                           TypeReference<T> type, Supplier<T> loader) {
        ConcurrentHashMap<String, Entry> cache =
                namespaces.computeIfAbsent(namespace, ns -> new ConcurrentHashMap<>());
        T hit = read(cache, key, type);
        if (hit != null) {
            return hit;
        }
        ReentrantLock lock = loadLocks.computeIfAbsent(namespace, ns -> new ReentrantLock());
        lock.lock();
        try {
            // 双检：等锁期间可能已被其它线程加载
            hit = read(cache, key, type);
            if (hit != null) {
                return hit;
            }
            T loaded = loader.get();
            if (loaded == null) {
                return null;
            }
            try {
                String json = objectMapper.writeValueAsString(loaded);
                long now = System.currentTimeMillis();
                evictIfNeeded(cache, now);
                cache.put(key, new Entry(json, now + ttlSeconds * 1000L));
                // 返回反序列化副本，loaded 原对象归调用方独占，改它不污染缓存
                return objectMapper.readValue(json, type);
            } catch (Exception e) {
                // 序列化失败（如类型不可序列化）时降级直通，不影响接口可用性
                log.warn("LocalCache 序列化失败，降级直通 ns={} key={}: {}", namespace, key, e.toString());
                return loaded;
            }
        } finally {
            lock.unlock();
        }
    }

    private <T> T read(ConcurrentHashMap<String, Entry> cache, String key, TypeReference<T> type) {
        Entry entry = cache.get(key);
        if (entry == null) {
            return null;
        }
        if (entry.expired(System.currentTimeMillis())) {
            cache.remove(key, entry);
            return null;
        }
        try {
            return objectMapper.readValue(entry.json(), type);
        } catch (Exception e) {
            log.warn("LocalCache 反序列化失败，淘汰该条目 key={}: {}", key, e.toString());
            cache.remove(key, entry);
            return null;
        }
    }

    /** 超限时先清过期，仍超限淘汰最早过期的条目直至低于上限 */
    private void evictIfNeeded(ConcurrentHashMap<String, Entry> cache, long now) {
        if (cache.size() < MAX_ENTRIES_PER_NAMESPACE) {
            return;
        }
        cache.entrySet().removeIf(e -> e.getValue().expired(now));
        while (cache.size() >= MAX_ENTRIES_PER_NAMESPACE) {
            cache.entrySet().stream()
                    .min(Comparator.comparingLong(e -> e.getValue().expireAtMillis()))
                    .map(Map.Entry::getKey)
                    .ifPresent(cache::remove);
        }
    }

    /** 失效一个或多个命名空间（写操作后调用，整组清理） */
    public void invalidate(String... namespaceNames) {
        for (String ns : namespaceNames) {
            ConcurrentHashMap<String, Entry> cache = namespaces.get(ns);
            if (cache != null) {
                cache.clear();
            }
        }
    }

    /** 全部失效（保留给运维/测试，业务代码优先用按命名空间失效） */
    public void invalidateAll() {
        namespaces.values().forEach(ConcurrentHashMap::clear);
    }

    /** 当前缓存条目总数（冒烟/排查用） */
    public int size() {
        return namespaces.values().stream().mapToInt(ConcurrentHashMap::size).sum();
    }
}
