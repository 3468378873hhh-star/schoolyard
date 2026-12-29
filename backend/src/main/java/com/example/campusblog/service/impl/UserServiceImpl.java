package com.example.campusblog.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.campusblog.dto.RegisterRequest;
import com.example.campusblog.entity.User;
import com.example.campusblog.mapper.UserMapper;
import com.example.campusblog.service.UserService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final PasswordEncoder passwordEncoder;

    public UserServiceImpl(PasswordEncoder passwordEncoder) {
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public User login(String username, String password) {
        User user = getBaseMapper().findByUsername(username);
        if (user != null && user.getStatus() == 1) {
            if (passwordEncoder.matches(password, user.getPassword())) {
                user.setPassword(null);
                return user;
            }
        }
        return null;
    }

    @Override
    public User register(RegisterRequest request) {
        // 去首尾空格（v2.8.1）：与登录侧一致，避免带空格注册后登不进来/邮箱判重漏检
        request.setUsername(request.getUsername().trim());
        request.setEmail(request.getEmail().trim());
        if (getBaseMapper().countByUsername(request.getUsername()) > 0) {
            throw new RuntimeException("用户名已存在");
        }
        
        if (getBaseMapper().countByEmail(request.getEmail()) > 0) {
            throw new RuntimeException("邮箱已被注册");
        }
        
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new RuntimeException("两次输入的密码不一致");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setNickname(request.getUsername());
        user.setRole(0);
        user.setStatus(1);
        
        save(user);
        user.setPassword(null);
        return user;
    }
}