package com.example.campusblog.service;

import com.example.campusblog.entity.Follow;

import java.util.List;

public interface FollowService {

    /** 关注（幂等）：已关注时不报错。@return true=本次新建关注，false=原本已关注 */
    boolean follow(Long userId, Long followId);

    /** 取消关注（幂等）：未关注时不报错。@return true=本次取消，false=原本未关注 */
    boolean unfollow(Long userId, Long followId);

    boolean isFollowing(Long userId, Long followId);

    int countFollowings(Long userId);

    int countFollowers(Long userId);

    List<Follow> getFollowings(Long userId);

    List<Follow> getFollowers(Long userId);
}