package com.example.campusblog.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campusblog.entity.Article;
import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.ArticleMapper;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.service.ArticleService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ArticleServiceImpl extends ServiceImpl<ArticleMapper, Article> implements ArticleService {

    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;

    public ArticleServiceImpl(UserMapper userMapper, JdbcTemplate jdbcTemplate) {
        this.userMapper = userMapper;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public List<Article> findByCategoryId(Long categoryId) {
        LambdaQueryWrapper<Article> wrapper = cardColumns(new LambdaQueryWrapper<>());
        wrapper.eq(Article::getCategoryId, categoryId)
               .eq(Article::getStatus, 1)
               .orderByDesc(Article::getCreatedAt);
        List<Article> articles = list(wrapper);
        fillAuthors(articles);
        return articles;
    }

    /** 列表卡片所需字段（不含正文 content，显著减小响应与 DB 传输，v2.5.0） */
    static LambdaQueryWrapper<Article> cardColumns(LambdaQueryWrapper<Article> wrapper) {
        return wrapper.select(Article::getId, Article::getTitle, Article::getSummary,
                Article::getCategoryId, Article::getAuthorId, Article::getCoverImage,
                Article::getViewCount, Article::getLikeCount, Article::getCommentCount,
                Article::getStatus, Article::getCreatedAt, Article::getUpdatedAt);
    }

    @Override
    public IPage<Article> pageArticles(Long categoryId, long page, long size) {
        LambdaQueryWrapper<Article> wrapper = cardColumns(new LambdaQueryWrapper<>());
        wrapper.eq(Article::getStatus, 1)
               .eq(categoryId != null, Article::getCategoryId, categoryId)
               .orderByDesc(Article::getCreatedAt);
        IPage<Article> result = page(new Page<>(page, size), wrapper);
        fillAuthors(result.getRecords());
        return result;
    }

    @Override
    public IPage<Article> pageArticlesFull(Long categoryId, long page, long size) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Article::getStatus, 1)
               .eq(categoryId != null, Article::getCategoryId, categoryId)
               .orderByDesc(Article::getCreatedAt);
        IPage<Article> result = page(new Page<>(page, size), wrapper);
        fillAuthors(result.getRecords());
        return result;
    }

    @Override
    public List<Article> hotArticles(int limit) {
        LambdaQueryWrapper<Article> wrapper = cardColumns(new LambdaQueryWrapper<>());
        wrapper.eq(Article::getStatus, 1)
               .orderByDesc(Article::getViewCount)
               .orderByDesc(Article::getLikeCount)
               .last("LIMIT " + Math.max(1, Math.min(limit, 20)));
        List<Article> articles = list(wrapper);
        fillAuthors(articles);
        return articles;
    }

    @Override
    @Transactional
    public Article findByIdWithView(Long id) {
        // 原子自增浏览量，避免并发下先查后改的丢失更新
        boolean updated = update(new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, id)
                .setSql("view_count = COALESCE(view_count, 0) + 1"));
        if (!updated) {
            return null;
        }
        Article article = getById(id);
        fillAuthors(List.of(article));
        return article;
    }

    @Override
    @Transactional
    public int like(Long id) {
        boolean updated = update(new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, id)
                .setSql("like_count = COALESCE(like_count, 0) + 1"));
        if (!updated) {
            return -1;
        }
        Article article = getById(id);
        return article.getLikeCount() == null ? 0 : article.getLikeCount();
    }

    @Override
    public List<Article> search(String keyword) {
        LambdaQueryWrapper<Article> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Article::getStatus, 1)
               .and(w -> w.like(Article::getTitle, keyword)
                          .or().like(Article::getContent, keyword)
                          .or().like(Article::getSummary, keyword))
               .orderByDesc(Article::getCreatedAt);
        List<Article> articles = list(wrapper);
        fillAuthors(articles);
        return articles;
    }

    @Override
    public void fillAuthorInfo(Collection<Article> articles) {
        fillAuthors(articles);
    }

    @Override
    @Transactional
    public int adjustLikeCount(Long id, int delta) {
        String sql = delta >= 0
                ? "like_count = COALESCE(like_count, 0) + 1"
                : "like_count = GREATEST(COALESCE(like_count, 0) - 1, 0)";
        boolean updated = update(new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, id)
                .setSql(sql));
        if (!updated) {
            return -1;
        }
        Article article = getById(id);
        return article.getLikeCount() == null ? 0 : article.getLikeCount();
    }

    @Override
    @Transactional
    public void incrementCommentCount(Long id) {
        update(new LambdaUpdateWrapper<Article>()
                .eq(Article::getId, id)
                .setSql("comment_count = COALESCE(comment_count, 0) + 1"));
    }

    /**
     * 批量填充卡片元信息（v2.7.0）：标签 chip / 收藏数 / 预计阅读分钟。
     * 三次 IN 批量查询，避免 N+1；任一查询失败只降级该项，不影响列表。
     * 阅读分钟：正文已加载时按去标签字数/400，列表瘦身查询时按
     * CHAR_LENGTH(content)/500 估算（含 HTML 标签的折算），至少 1 分钟。
     */
    private void fillCardMeta(Collection<Article> articles) {
        if (articles == null || articles.isEmpty()) return;
        List<Long> ids = articles.stream().map(Article::getId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (ids.isEmpty()) {
            return;
        }
        String placeholders = String.join(",", java.util.Collections.nCopies(ids.size(), "?"));
        Map<Long, List<String>> tagMap = new java.util.HashMap<>();
        try {
            jdbcTemplate.query(
                    "SELECT x.article_id AS owner_id, t.name AS name FROM article_tags x "
                            + "JOIN tags t ON t.id = x.tag_id WHERE x.article_id IN ("
                            + placeholders + ") ORDER BY t.id",
                    rs -> {
                        tagMap.computeIfAbsent(rs.getLong("owner_id"),
                                k -> new java.util.ArrayList<>()).add(rs.getString("name"));
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        Map<Long, Integer> favoriteMap = new java.util.HashMap<>();
        try {
            jdbcTemplate.query(
                    "SELECT article_id, COUNT(*) AS cnt FROM article_favorites "
                            + "WHERE article_id IN (" + placeholders + ") GROUP BY article_id",
                    rs -> {
                        favoriteMap.put(rs.getLong("article_id"), rs.getInt("cnt"));
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        Map<Long, Long> lengthMap = new java.util.HashMap<>();
        try {
            jdbcTemplate.query(
                    "SELECT id, CHAR_LENGTH(content) AS len FROM articles WHERE id IN ("
                            + placeholders + ")",
                    rs -> {
                        lengthMap.put(rs.getLong("id"), rs.getLong("len"));
                    }, ids.toArray());
        } catch (Exception ignored) {
        }
        for (Article a : articles) {
            a.setTags(tagMap.getOrDefault(a.getId(), List.of()));
            a.setFavoriteCount(favoriteMap.getOrDefault(a.getId(), 0));
            if (a.getContent() != null && !a.getContent().isBlank()) {
                int chars = a.getContent().replaceAll("<[^>]+>", "").length();
                a.setReadingMinutes(Math.max(1, (int) Math.ceil(chars / 400.0)));
            } else {
                long len = lengthMap.getOrDefault(a.getId(), 0L);
                a.setReadingMinutes(Math.max(1, (int) Math.ceil(len / 500.0)));
            }
        }
    }

    /** 批量填充作者昵称/头像（一次 IN 查询，避免 N+1） */
    private void fillAuthors(Collection<Article> articles) {
        fillCardMeta(articles);
        List<Long> authorIds = articles.stream()
                .map(Article::getAuthorId)
                .filter(Objects::nonNull)
                .distinct()
                .collect(Collectors.toList());
        if (authorIds.isEmpty()) {
            return;
        }
        Map<Long, User> authors = userMapper.selectBatchIds(authorIds).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        for (Article article : articles) {
            User author = authors.get(article.getAuthorId());
            if (author != null) {
                article.setAuthorName(author.getNickname() != null
                        ? author.getNickname() : author.getUsername());
                article.setAuthorAvatar(author.getAvatar());
            }
        }
    }
}
