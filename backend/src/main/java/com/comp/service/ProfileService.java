package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.comp.dto.ProfileUpdateRequest;
import com.comp.entity.CompCollege;
import com.comp.entity.CompUser;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final CompUserMapper userMapper;
    private final CompCollegeMapper collegeMapper;
    private final WorkflowService workflowService;

    public Result<Map<String, Object>> get() {
        CompUser user = currentUser();
        if (user == null) return Result.fail(401, "用户不存在");
        return Result.ok(toView(user));
    }

    @Transactional
    public Result<Map<String, Object>> update(ProfileUpdateRequest request) {
        CompUser user = currentUser();
        if (user == null) return Result.fail(401, "用户不存在");
        String phone = trim(request == null ? null : request.phone());
        String email = trim(request == null ? null : request.email());
        if (phone.length() > 20) return Result.fail("手机号不能超过 20 个字符");
        if (!phone.isBlank() && !phone.matches("[0-9+\\- ]{6,20}")) {
            return Result.fail("手机号格式不正确");
        }
        if (email.length() > 64) return Result.fail("邮箱不能超过 64 个字符");
        if (!email.isBlank() && !EMAIL_PATTERN.matcher(email).matches()) {
            return Result.fail("邮箱格式不正确");
        }

        userMapper.update(null, new LambdaUpdateWrapper<CompUser>()
                .eq(CompUser::getId, user.getId())
                .set(CompUser::getPhone, phone.isBlank() ? null : phone)
                .set(CompUser::getEmail, email.isBlank() ? null : email));
        workflowService.record("修改个人联系方式", "USER", user.getId(),
                "更新手机号和邮箱");
        user.setPhone(phone.isBlank() ? null : phone);
        user.setEmail(email.isBlank() ? null : email);
        return Result.ok(toView(user));
    }

    private CompUser currentUser() {
        Long userId = UserContext.userId();
        return userId == null ? null : userMapper.selectById(userId);
    }

    private Map<String, Object> toView(CompUser user) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", user.getId());
        result.put("username", user.getUsername());
        result.put("realName", user.getRealName());
        result.put("userType", user.getUserType());
        result.put("status", user.getStatus());
        result.put("collegeId", user.getCollegeId());
        if (user.getCollegeId() != null) {
            CompCollege college = collegeMapper.selectById(user.getCollegeId());
            result.put("collegeName", college == null ? null : college.getName());
        }
        result.put("major", user.getMajor());
        result.put("grade", user.getGrade());
        result.put("className", user.getClassName());
        result.put("phone", user.getPhone());
        result.put("email", user.getEmail());
        result.put("createTime", user.getCreateTime());
        return result;
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
