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
    public boolean follow(Long userId, Long followId) {
        if (userId.equals(followId)) {
            throw new RuntimeException("不能关注自己");
        }
        // 幂等（v2.6.0）：重复关注直接成功返回，不报错、不重复计数；
        // 唯一键 uk_user_follow 兜底并发，插入冲突同样视为已关注
        if (isFollowing(userId, followId)) {
            return false;
        }
        try {
            followMapper.insert(new Follow(userId, followId));
            return true;
        } catch (org.springframework.dao.DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    @Transactional
    public boolean unfollow(Long userId, Long followId) {
        // 幂等（v2.6.0）：未关注时取消也成功返回
        if (!isFollowing(userId, followId)) {
            return false;
        }
        followMapper.unfollow(userId, followId);
        return true;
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