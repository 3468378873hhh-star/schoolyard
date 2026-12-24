package com.example.campusblog.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.campusblog.dto.RegisterRequest;
import com.example.campusblog.entity.User;

public interface UserService extends IService<User> {
    User login(String username, String password);
    User register(RegisterRequest request);
}