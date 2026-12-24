package com.example.campusblog.service.impl;

import com.example.campusblog.entity.Follow;
import com.example.campusblog.mapper.FollowMapper;
import com.example.campusblog.service.FollowService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FollowServiceImpl implements FollowService {

    @Autowired
    private FollowMapper followMapper;

    @Override
    @Transactional
    public void follow(Long userId, Long followId) {
        if (userId.equals(followId)) {
            throw new RuntimeException("不能关注自己");
        }
        if (isFollowing(userId, followId)) {
            throw new RuntimeException("已经关注该用户");
        }
        Follow follow = new Follow(userId, followId);
        followMapper.insert(follow);
    }

    @Override
    @Transactional
    public void unfollow(Long userId, Long followId) {
        if (!isFollowing(userId, followId)) {
            throw new RuntimeException("未关注该用户");
        }
        followMapper.unfollow(userId, followId);
    }

    @Override
    public boolean isFollowing(Long userId, Long followId) {
        return followMapper.isFollowing(userId, followId) > 0;
    }

    @Override
    public int countFollowings(Long userId) {
        return followMapper.countFollowings(userId);
    }

    @Override
    public int countFollowers(Long userId) {
        return followMapper.countFollowers(userId);
    }

    @Override
    public List<Follow> getFollowings(Long userId) {
        return followMapper.findByUserId(userId);
    }

    @Override
    public List<Follow> getFollowers(Long userId) {
        return followMapper.findByFollowId(userId);
    }
}