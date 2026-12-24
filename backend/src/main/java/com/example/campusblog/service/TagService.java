package com.example.campusblog.service;

import com.example.campusblog.entity.Tag;

import java.util.List;

public interface TagService {

    Tag save(Tag tag);

    Tag getById(Long id);

    List<Tag> getAll();

    void deleteById(Long id);

    void bindTags(Long articleId, List<Long> tagIds);

    List<Tag> getTagsByArticleId(Long articleId);

    List<Long> getArticleIdsByTagId(Long tagId);
}