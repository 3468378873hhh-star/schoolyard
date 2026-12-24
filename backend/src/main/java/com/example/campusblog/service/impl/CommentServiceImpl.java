package com.example.campusblog.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campusblog.entity.Comment;
import com.example.campusblog.mapper.CommentMapper;
import com.example.campusblog.service.CommentService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CommentServiceImpl extends ServiceImpl<CommentMapper, Comment> implements CommentService {

    @Override
    public List<Comment> findByArticleId(Long articleId) {
        return getBaseMapper().findByArticleId(articleId);
    }
}