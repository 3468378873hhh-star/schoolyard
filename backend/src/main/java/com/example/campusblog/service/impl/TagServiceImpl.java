package com.example.campusblog.service.impl;

import com.example.campusblog.entity.ArticleTag;
import com.example.campusblog.entity.Tag;
import com.example.campusblog.mapper.ArticleTagMapper;
import com.example.campusblog.mapper.TagMapper;
import com.example.campusblog.service.TagService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class TagServiceImpl implements TagService {

    @Autowired
    private TagMapper tagMapper;

    @Autowired
    private ArticleTagMapper articleTagMapper;

    @Override
    public Tag save(Tag tag) {
        Tag existingTag = tagMapper.findByName(tag.getName());
        if (existingTag != null) {
            return existingTag;
        }
        tagMapper.insert(tag);
        return tag;
    }

    @Override
    public Tag getById(Long id) {
        return tagMapper.selectById(id);
    }

    @Override
    public List<Tag> getAll() {
        return tagMapper.findAllActive();
    }

    @Override
    @Transactional
    public void deleteById(Long id) {
        articleTagMapper.deleteByTagId(id);
        Tag tag = tagMapper.selectById(id);
        if (tag != null) {
            tag.setStatus(0);
            tagMapper.updateById(tag);
        }
    }

    @Override
    @Transactional
    public void bindTags(Long articleId, List<Long> tagIds) {
        articleTagMapper.deleteByArticleId(articleId);
        if (tagIds != null && !tagIds.isEmpty()) {
            for (Long tagId : tagIds) {
                ArticleTag articleTag = new ArticleTag(articleId, tagId);
                articleTagMapper.insert(articleTag);
            }
        }
    }

    @Override
    public List<Tag> getTagsByArticleId(Long articleId) {
        List<Long> tagIds = articleTagMapper.findTagIdsByArticleId(articleId);
        List<Tag> tags = new ArrayList<>();
        for (Long tagId : tagIds) {
            Tag tag = tagMapper.selectById(tagId);
            if (tag != null && tag.getStatus() == 1) {
                tags.add(tag);
            }
        }
        return tags;
    }

    @Override
    public List<Long> getArticleIdsByTagId(Long tagId) {
        return articleTagMapper.findArticleIdsByTagId(tagId);
    }
}