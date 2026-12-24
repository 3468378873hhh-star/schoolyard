package com.example.campusblog.service;

import com.example.campusblog.entity.Follow;

import java.util.List;

public interface FollowService {

    void follow(Long userId, Long followId);

    void unfollow(Long userId, Long followId);

    boolean isFollowing(Long userId, Long followId);

    int countFollowings(Long userId);

    int countFollowers(Long userId);

    List<Follow> getFollowings(Long userId);

    List<Follow> getFollowers(Long userId);
}