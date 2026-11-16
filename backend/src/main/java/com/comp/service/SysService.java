package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.UserView;
import com.comp.entity.CompAuditLog;
import com.comp.entity.CompCollege;
import com.comp.entity.CompMajor;
import com.comp.entity.CompUser;
import com.comp.mapper.CompAuditLogMapper;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompMajorMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysService {

    private final CompUserMapper userMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompMajorMapper majorMapper;
    private final CompAuditLogMapper logMapper;
    private final PasswordService passwordService;

    public Result<List<Map<String, Object>>> org() {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以查看组织架构");
        List<CompCollege> colleges = collegeMapper.selectList(
                new LambdaQueryWrapper<CompCollege>().orderByAsc(CompCollege::getId));
        return Result.ok(colleges.stream().map(college -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", college.getId());
            row.put("name", college.getName());
            List<CompMajor> majors = majorMapper.selectList(
                    new LambdaQueryWrapper<CompMajor>().eq(CompMajor::getCollegeId, college.getId()));
            row.put("majors", majors.stream().map(CompMajor::getName).collect(Collectors.toList()));
            return row;
        }).collect(Collectors.toList()));
    }

    public Result<List<UserView>> users(String type, String keyword) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以查看账号");
        LambdaQueryWrapper<CompUser> query = new LambdaQueryWrapper<>();
        if (type != null && !type.isBlank()) query.eq(CompUser::getUserType, type);
        if (keyword != null && !keyword.isBlank()) {
            query.and(w -> w.like(CompUser::getRealName, keyword).or().like(CompUser::getUsername, keyword));
        }
        return Result.ok(userMapper.selectList(query.orderByAsc(CompUser::getId))
                .stream().map(UserView::from).toList());
    }

    public Result<UserView> createUser(CompUser user) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以新增账号");
        if (user.getUsername() == null || user.getUsername().isBlank()
                || user.getRealName() == null || user.getRealName().isBlank()) {
            return Result.fail("请填写账号和姓名");
        }
        if (userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUsername, user.getUsername())) > 0) {
            return Result.fail("登录账号已存在");
        }
        if (user.getUserType() == null) user.setUserType("STUDENT");
        if (user.getStatus() == null) user.setStatus(1);
        String initialPassword = user.getPassword() == null || user.getPassword().isBlank()
                ? "1234" : user.getPassword();
        user.setPassword(passwordService.encode(initialPassword));
        userMapper.insert(user);
        return Result.ok(UserView.from(user));
    }

    public Result<?> toggleUser(Long id, Integer status) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以启停账号");
        CompUser user = new CompUser();
        user.setId(id);
        user.setStatus(status);
        userMapper.updateById(user);
        return Result.ok();
    }

    public Result<?> resetPwd(Long id) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以重置密码");
        CompUser user = new CompUser();
        user.setId(id);
        user.setPassword(passwordService.encode("1234"));
        userMapper.updateById(user);
        return Result.ok();
    }

    public Result<Map<String, List<String>>> dict() {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以查看数据字典");
        Map<String, List<String>> result = new LinkedHashMap<>();
        result.put("竞赛级别", List.of("国家级", "省级", "校级"));
        result.put("竞赛类别", List.of("创新创业", "学科专业", "科技学术", "技能", "文体艺术"));
        result.put("参赛形式", List.of("个人赛", "团队赛"));
        result.put("获奖等级", List.of("特等奖", "一等奖", "二等奖", "三等奖", "优秀奖"));
        result.put("审核状态", List.of("待提交", "审批中", "通过", "不通过"));
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> logs() {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以查看操作日志");
        List<CompAuditLog> logs = logMapper.selectList(
                new LambdaQueryWrapper<CompAuditLog>().orderByDesc(CompAuditLog::getId).last("limit 100"));
        return Result.ok(logs.stream().map(log -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", log.getId());
            row.put("action", log.getAction());
            row.put("bizType", log.getBizType());
            row.put("detail", log.getDetail());
            row.put("createTime", log.getCreateTime());
            CompUser user = userMapper.selectById(log.getUserId());
            row.put("userName", user == null ? "" : user.getRealName());
            return row;
        }).collect(Collectors.toList()));
    }
}
