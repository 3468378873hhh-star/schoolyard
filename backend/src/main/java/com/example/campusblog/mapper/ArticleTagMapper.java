package com.example.campusblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campusblog.entity.ArticleTag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Delete;

import java.util.List;

@Mapper
public interface ArticleTagMapper extends BaseMapper<ArticleTag> {

    @Select("SELECT tag_id FROM article_tags WHERE article_id = #{articleId}")
    List<Long> findTagIdsByArticleId(Long articleId);

    @Select("SELECT article_id FROM article_tags WHERE tag_id = #{tagId}")
    List<Long> findArticleIdsByTagId(Long tagId);

    @Delete("DELETE FROM article_tags WHERE article_id = #{articleId}")
    void deleteByArticleId(Long articleId);

    @Delete("DELETE FROM article_tags WHERE tag_id = #{tagId}")
    void deleteByTagId(Long tagId);
}