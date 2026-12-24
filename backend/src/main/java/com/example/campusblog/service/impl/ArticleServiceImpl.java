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

    public ArticleServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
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

    /** 批量填充作者昵称/头像（一次 IN 查询，避免 N+1） */
    private void fillAuthors(Collection<Article> articles) {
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
