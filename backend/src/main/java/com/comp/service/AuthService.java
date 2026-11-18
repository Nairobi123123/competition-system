package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.JwtUtil;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompUser;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CompUserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final PasswordService passwordService;
    private final LoginAttemptService loginAttemptService;
    private final CompCollegeMapper collegeMapper;

    public Result<Map<String, Object>> login(Map<String, String> body, String clientIp) {
        String username = body == null ? "" : body.getOrDefault("username", "").trim();
        String password = body == null ? null : body.get("password");
        if (username.isBlank() || password == null || password.isBlank()) {
            return Result.fail("请输入账号和密码");
        }
        if (loginAttemptService.blocked(username, clientIp)) {
            return Result.fail(429, "登录失败次数过多，请 15 分钟后再试");
        }
        CompUser user = userMapper.selectOne(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUsername, username));
        if (user == null || (user.getStatus() != null && user.getStatus() == 0)
                || !passwordService.matches(password, user.getPassword())) {
            loginAttemptService.failure(username, clientIp);
            return Result.fail("账号或密码错误");
        }
        loginAttemptService.success(username, clientIp);
        if (passwordService.needsUpgrade(user.getPassword())) {
            user.setPassword(passwordService.encode(password));
            userMapper.updateById(user);
        }
        int tokenVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        String token = jwtUtil.generate(
                user.getId(), user.getUsername(), user.getUserType(), tokenVersion);
        Map<String, Object> data = new HashMap<>();
        data.put("token", token);
        data.put("user", buildUserInfo(user));
        return Result.ok(data);
    }

    public Result<?> changePassword(Map<String, String> body) {
        Long userId = UserContext.userId();
        if (userId == null) return Result.fail(401, "未登录");
        CompUser user = userMapper.selectById(userId);
        if (user == null) return Result.fail("用户不存在");
        String oldPassword = body.get("oldPassword");
        String newPassword = body.get("newPassword");
        if (!passwordService.matches(oldPassword, user.getPassword())) {
            return Result.fail("原密码错误");
        }
        if (newPassword == null || newPassword.length() < 8 || newPassword.length() > 32) {
            return Result.fail("新密码长度应为 8 至 32 位");
        }
        if (newPassword.equals(oldPassword)) return Result.fail("新密码不能与原密码相同");
        user.setPassword(passwordService.encode(newPassword));
        user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        user.setMustChangePassword(0);
        userMapper.updateById(user);
        return Result.ok();
    }

    public Result<Map<String, Object>> currentUser() {
        Long userId = UserContext.userId();
        if (userId == null) return Result.fail(401, "未登录");
        CompUser user = userMapper.selectById(userId);
        return user == null ? Result.fail("用户不存在") : Result.ok(buildUserInfo(user));
    }

    private Map<String, Object> buildUserInfo(CompUser user) {
        Map<String, Object> result = new HashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("realName", user.getRealName());
        result.put("userType", user.getUserType());
        result.put("collegeId", user.getCollegeId());
        if (user.getCollegeId() != null) {
            var college = collegeMapper.selectById(user.getCollegeId());
            result.put("collegeName", college == null ? null : college.getName());
        }
        result.put("major", user.getMajor());
        result.put("className", user.getClassName());
        result.put("mustChangePassword",
                Objects.equals(user.getMustChangePassword(), 1));
        return result;
    }
}
