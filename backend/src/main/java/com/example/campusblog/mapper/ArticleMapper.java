package com.example.campusblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campusblog.entity.Article;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ArticleMapper extends BaseMapper<Article> {
}