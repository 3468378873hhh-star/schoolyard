package com.example.campusblog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.campusblog.entity.Category;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
}