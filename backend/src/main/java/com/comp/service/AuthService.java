package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.JwtUtil;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompUser;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final CompUserMapper userMapper;
    private final JwtUtil jwtUtil;
    private final PasswordService passwordService;

    public Result<Map<String, Object>> login(Map<String, String> body) {
        CompUser user = userMapper.selectOne(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUsername, body.get("username")));
        if (user == null) return Result.fail("账号不存在");
        if (user.getStatus() != null && user.getStatus() == 0) return Result.fail("账号已禁用");
        String password = body.get("password");
        if (passwordService.matches(password, user.getPassword())) {
            if (passwordService.needsUpgrade(user.getPassword())) {
                user.setPassword(passwordService.encode(password));
                userMapper.updateById(user);
            }
            String token = jwtUtil.generate(user.getId(), user.getUsername(), user.getUserType());
            Map<String, Object> data = new HashMap<>();
            data.put("token", token);
            data.put("user", buildUserInfo(user));
            return Result.ok(data);
        }
        return Result.fail("密码错误");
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
        if (newPassword == null || newPassword.length() < 4 || newPassword.length() > 32) {
            return Result.fail("新密码长度应为 4 至 32 位");
        }
        if (newPassword.equals(oldPassword)) return Result.fail("新密码不能与原密码相同");
        user.setPassword(passwordService.encode(newPassword));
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
        result.put("major", user.getMajor());
        result.put("className", user.getClassName());
        return result;
    }
}
