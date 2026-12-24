package com.example.campusblog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campusblog.entity.Comment;

import java.util.List;

public interface CommentService extends IService<Comment> {
    List<Comment> findByArticleId(Long articleId);
}