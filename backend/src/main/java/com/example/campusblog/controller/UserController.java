package com.example.campusblog.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.campusblog.dto.RegisterRequest;
import com.example.campusblog.entity.User;
import com.example.campusblog.service.AuthService;
import com.example.campusblog.service.LoginAttemptService;
import com.example.campusblog.service.UserService;
import com.example.campusblog.util.Responses;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/user")
public class UserController {

    private final UserService userService;
    private final PasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final LoginAttemptService loginAttemptService;

    public UserController(UserService userService, PasswordEncoder passwordEncoder,
                          AuthService authService, LoginAttemptService loginAttemptService) {
        this.userService = userService;
        this.passwordEncoder = passwordEncoder;
        this.authService = authService;
        this.loginAttemptService = loginAttemptService;
    }

    /** 用户列表为管理接口（v2.6.0）：仅管理员可访问，普通/未登录用户返回无权限 */
    @GetMapping
    public ResponseEntity<Map<String, Object>> list(HttpServletRequest request) {
        if (!authService.isAdmin(authService.currentUser(request))) {
            return Responses.fail("无权限：仅管理员可查看用户列表");
        }
        Map<String, Object> result = new HashMap<>();
        List<User> users = userService.list();
        // 隐私（v2.5.0）：公开列表不暴露密码与邮箱（无 token 鉴权，无法区分本人/管理员）
        users.forEach(UserController::stripPrivate);
        result.put("success", true);
        result.put("data", users);
        return ResponseEntity.ok(result);
    }
    @PostMapping("/login")
    public ResponseEntity<Map<String, Object>> login(@RequestBody Map<String, String> params,
                                                     HttpServletRequest request,
                                                     HttpServletResponse response) {
        // 去首尾空格（v2.8.1）：手机键盘/自动填充常带空格，此前直接报用户名或密码错误
        String username = params.get("username") == null ? null : params.get("username").trim();
        String password = params.get("password");

        Map<String, Object> result = new HashMap<>();

        // 登录失败锁定（v2.6.0）：同一账号+IP 连续失败 5 次锁定 15 分钟
        long lockedSeconds = loginAttemptService.lockedRemainingSeconds(username, request);
        if (lockedSeconds > 0) {
            result.put("success", false);
            result.put("message", "登录失败次数过多，请 " + ((lockedSeconds + 59) / 60)
                    + " 分钟后再试");
            return ResponseEntity.ok(result);
        }

        User user = (username == null || password == null)
                ? null : userService.login(username, password);
        if (user != null) {
            loginAttemptService.recordSuccess(username, request);
            // 下发登录态 Cookie（v2.6.0）：后续写操作以此为准，不再信任请求体 userId
            authService.writeAuthCookie(request, response, user.getId());
            result.put("success", true);
            result.put("message", "登录成功");
            result.put("data", user);
            // 默认密码强制改密提示（v3.1.0）：种子账号仍用默认密码时前端弹窗改密；
            // 只对已知种子用户名做一次 BCrypt 比对，不增加普通登录开销
            result.put("mustChangePassword", isSeedAccountWithDefaultPassword(username, password));
        } else {
            loginAttemptService.recordFailure(username, request);
            result.put("success", false);
            result.put("message", "用户名或密码错误");
        }

        return ResponseEntity.ok(result);
    }

    /**
     * 退出登录（v2.8.1）：清除登录 Cookie。此前前端退出只删 localStorage，
     * Cookie 仍有效 7 天，服务端登录态并未真正退出（换账号/共用设备有隐患）。
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request,
                                                      HttpServletResponse response) {
        authService.clearAuthCookie(request, response);
        Map<String, Object> result = new HashMap<>();
        result.put("success", true);
        result.put("message", "已退出登录");
        return ResponseEntity.ok(result);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getUserById(@PathVariable Long id) {
        Map<String, Object> result = new HashMap<>();
        User user = userService.getById(id);
        if (user != null) {
            // 隐私（v2.5.0）：公开详情不暴露密码与邮箱；本人邮箱仅登录/注册响应返回
            stripPrivate(user);
            result.put("success", true);
            result.put("data", user);
        } else {
            result.put("success", false);
            result.put("message", "用户不存在");
        }
        return ResponseEntity.ok(result);
    }

    private static final java.util.Set<String> SEED_USERNAMES = java.util.Set.of(
            "admin", "zhangwei", "lili", "wangqiang", "chenjing",
            "liuyang", "zhaomin", "sunlei", "wuhao");

    private boolean isSeedAccountWithDefaultPassword(String username, String password) {
        return username != null && SEED_USERNAMES.contains(username)
                && "123456".equals(password);
    }

    /**
     * 管理员启用/禁用用户（v3.1.0）：清理测试/垃圾账号用禁用代替硬删
     * （保留其内容关联完整性）；禁用后该账号无法登录。不能禁用自己或管理员。
     */
    @PutMapping("/{id}/status")
    public ResponseEntity<Map<String, Object>> updateStatus(
            @PathVariable Long id, @RequestBody Map<String, Object> params,
            HttpServletRequest request) {
        User current = authService.currentUser(request);
        if (!authService.isAdmin(current)) {
            return Responses.fail("无权限：仅管理员可管理用户状态");
        }
        User target = userService.getById(id);
        if (target == null) {
            return Responses.fail("用户不存在");
        }
        Object statusObj = params.get("status");
        int status = statusObj instanceof Number n ? n.intValue() : -1;
        if (status != 0 && status != 1) {
            return Responses.fail("状态只能为 0（禁用）或 1（启用）");
        }
        if (status == 0 && (id.equals(current.getId()) || authService.isAdmin(target))) {
            return Responses.fail("不能禁用自己或管理员账号");
        }
        target.setStatus(status);
        boolean ok = userService.updateById(target);
        return ok ? Responses.ok(status == 0 ? "已禁用该用户" : "已启用该用户",
                Map.of("id", id, "status", status))
                : Responses.fail("操作失败");
    }

    /** 去掉公开接口不应暴露的字段 */
    private static void stripPrivate(User user) {
        user.setPassword(null);
        user.setEmail(null);
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request,
                                                        HttpServletRequest httpRequest,
                                                        HttpServletResponse response) {
        Map<String, Object> result = new HashMap<>();
        
        try {
            User user = userService.register(request);
            // 注册即登录：下发登录态 Cookie（v2.6.0）
            authService.writeAuthCookie(httpRequest, response, user.getId());
            result.put("success", true);
            result.put("message", "注册成功");
            result.put("data", user);
        } catch (RuntimeException e) {
            result.put("success", false);
            result.put("message",
                    com.example.campusblog.config.GlobalExceptionHandler.safeMessage(e.getMessage()));
        }
        
        return ResponseEntity.ok(result);
    }

    /**
     * 重置密码（v2.6.0 收紧）：此前任何人无需登录即可重置任意账号密码（含管理员）。
     * 现在仅两种情况允许：管理员重置任意账号；本人登录后凭原密码修改自己的密码
     * （body 传 password=新密码、currentPassword=原密码）。
     * 改密后旧登录令牌因密码指纹变化自动失效，需重新登录。
     */
    @PostMapping("/reset-password/{id}")
    public ResponseEntity<Map<String, Object>> resetPassword(@PathVariable Long id,
                                                             @RequestBody Map<String, String> params,
                                                             HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();

        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再修改密码");
            return ResponseEntity.ok(result);
        }
        boolean self = id.equals(current.getId());
        if (!self && !authService.isAdmin(current)) {
            result.put("success", false);
            result.put("message", "无权限：只能修改自己的密码");
            return ResponseEntity.ok(result);
        }

        User user = userService.getById(id);
        if (user == null) {
            result.put("success", false);
            result.put("message", "用户不存在");
            return ResponseEntity.ok(result);
        }

        String newPassword = params.get("password");
        if (newPassword == null || newPassword.length() < 6) {
            result.put("success", false);
            result.put("message", "新密码长度至少 6 位");
            return ResponseEntity.ok(result);
        }
        if (self && !authService.isAdmin(current)) {
            String currentPassword = params.get("currentPassword");
            if (currentPassword == null
                    || !passwordEncoder.matches(currentPassword, user.getPassword())) {
                result.put("success", false);
                result.put("message", "原密码不正确");
                return ResponseEntity.ok(result);
            }
        }

        user.setPassword(passwordEncoder.encode(newPassword));
        boolean success = userService.updateById(user);

        result.put("success", success);
        result.put("message", success ? "密码重置成功，请重新登录" : "密码重置失败");
        return ResponseEntity.ok(result);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Map<String, Object>> update(@PathVariable Long id, @RequestBody User user,
                                                      HttpServletRequest request) {
        Map<String, Object> result = new HashMap<>();

        // 资料修改权限（v2.6.0）：只能改本人，管理员除外；角色/状态/用户名不在此接口可改范围
        User current = authService.currentUser(request);
        if (current == null) {
            result.put("success", false);
            result.put("message", "请先登录后再修改资料");
            return ResponseEntity.ok(result);
        }
        if (!id.equals(current.getId()) && !authService.isAdmin(current)) {
            result.put("success", false);
            result.put("message", "无权限：只能修改自己的资料");
            return ResponseEntity.ok(result);
        }

        User existingUser = userService.getById(id);
        if (existingUser == null) {
            result.put("success", false);
            result.put("message", "用户不存在");
            return ResponseEntity.ok(result);
        }
        
        if (user.getNickname() != null) {
            existingUser.setNickname(user.getNickname());
        }
        if (user.getEmail() != null && !user.getEmail().equals(existingUser.getEmail())) {
            // 邮箱唯一性校验（v2.6.0）：不能改成他人已注册的邮箱
            boolean emailTaken = userService.count(new LambdaQueryWrapper<User>()
                    .eq(User::getEmail, user.getEmail())
                    .ne(User::getId, id)) > 0;
            if (emailTaken) {
                result.put("success", false);
                result.put("message", "该邮箱已被其他账号使用");
                return ResponseEntity.ok(result);
            }
            existingUser.setEmail(user.getEmail());
        }
        if (user.getAvatar() != null) {
            existingUser.setAvatar(user.getAvatar());
        }
        
        boolean success = userService.updateById(existingUser);
        
        result.put("success", success);
        result.put("message", success ? "更新成功" : "更新失败");
        return ResponseEntity.ok(result);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationExceptions(MethodArgumentNotValidException ex) {
        Map<String, Object> result = new HashMap<>();
        Map<String, String> errors = new HashMap<>();
        
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        
        result.put("success", false);
        result.put("message", "表单验证失败");
        result.put("errors", errors);
        
        return ResponseEntity.ok(result);
    }
}