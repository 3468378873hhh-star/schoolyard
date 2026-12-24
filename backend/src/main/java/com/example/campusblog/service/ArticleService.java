package com.example.campusblog.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campusblog.entity.Article;

import java.util.List;

public interface ArticleService extends IService<Article> {
    List<Article> findByCategoryId(Long categoryId);

    /** 分页查询已发布文章（categoryId 为 null 时查全部），结果已填充作者信息 */
    IPage<Article> pageArticles(Long categoryId, long page, long size);

    /** 热门文章：按浏览量、点赞数降序取前 limit 篇，已填充作者信息 */
    List<Article> hotArticles(int limit);

    /** 查看文章详情并原子自增浏览量，已填充作者信息；不存在返回 null */
    Article findByIdWithView(Long id);

    /** 点赞：原子自增 like_count，返回最新点赞数；文章不存在返回 -1 */
    int like(Long id);

    List<Article> search(String keyword);
}
