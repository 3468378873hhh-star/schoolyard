package com.example.campusblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campusblog.entity.Follow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface FollowMapper extends BaseMapper<Follow> {

    @Select("SELECT * FROM follows WHERE user_id = #{userId}")
    List<Follow> findByUserId(Long userId);

    @Select("SELECT * FROM follows WHERE follow_id = #{followId}")
    List<Follow> findByFollowId(Long followId);

    @Select("SELECT COUNT(*) FROM follows WHERE user_id = #{userId}")
    int countFollowings(Long userId);

    @Select("SELECT COUNT(*) FROM follows WHERE follow_id = #{userId}")
    int countFollowers(Long userId);

    @Select("SELECT COUNT(*) FROM follows WHERE user_id = #{userId} AND follow_id = #{followId}")
    int isFollowing(Long userId, Long followId);

    @Delete("DELETE FROM follows WHERE user_id = #{userId} AND follow_id = #{followId}")
    void unfollow(Long userId, Long followId);
}