package com.example.campusblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campusblog.entity.Tag;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface TagMapper extends BaseMapper<Tag> {

    @Select("SELECT * FROM tags WHERE status = 1 ORDER BY created_at DESC")
    List<Tag> findAllActive();

    @Select("SELECT * FROM tags WHERE name = #{name}")
    Tag findByName(String name);
}