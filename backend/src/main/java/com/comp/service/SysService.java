package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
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
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysService {

    private static final Set<String> USER_TYPES = Set.of(
            "STUDENT", "TEACHER", "COLLEGE_ADMIN", "SCHOOL_ADMIN", "EXPERT", "SYS_ADMIN"
    );

    private final CompUserMapper userMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompMajorMapper majorMapper;
    private final CompAuditLogMapper logMapper;
    private final PasswordService passwordService;
    private final WorkflowService workflowService;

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

    public Result<Map<String, Object>> createUser(CompUser user) {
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
        if (!USER_TYPES.contains(user.getUserType())) return Result.fail("用户角色不正确");
        if (user.getStatus() == null) user.setStatus(1);
        if (!Set.of(0, 1).contains(user.getStatus())) return Result.fail("账号状态只能是启用或停用");
        if (Set.of("STUDENT", "TEACHER", "COLLEGE_ADMIN").contains(user.getUserType())
                && user.getCollegeId() == null) {
            return Result.fail("该角色必须绑定所属学院");
        }
        if ("STUDENT".equals(user.getUserType())
                && (user.getGrade() == null || user.getGrade().isBlank())) {
            return Result.fail("学生账号必须填写年级");
        }
        if ("STUDENT".equals(user.getUserType()) && user.getMajor() != null
                && !user.getMajor().isBlank()) {
            CompMajor major = majorMapper.selectOne(new LambdaQueryWrapper<CompMajor>()
                    .eq(CompMajor::getCollegeId, user.getCollegeId())
                    .eq(CompMajor::getName, user.getMajor().trim())
                    .eq(CompMajor::getEnabled, 1)
                    .orderByAsc(CompMajor::getId)
                    .last("limit 1"));
            user.setMajorId(major == null ? null : major.getId());
        }
        boolean generatedPassword = user.getPassword() == null || user.getPassword().isBlank();
        String initialPassword = generatedPassword
                ? passwordService.temporaryPassword() : user.getPassword();
        if (initialPassword.length() < 8 || initialPassword.length() > 32) {
            return Result.fail("初始密码长度应为 8 至 32 位");
        }
        user.setPassword(passwordService.encode(initialPassword));
        user.setTokenVersion(0);
        userMapper.insert(user);
        workflowService.record("创建账号", "USER", user.getId(),
                "创建账号：" + user.getUsername() + "，角色：" + user.getUserType());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", UserView.from(user));
        data.put("temporaryPassword", generatedPassword ? initialPassword : null);
        return Result.ok(data);
    }

    public Result<?> toggleUser(Long id, Integer status) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以启停账号");
        if (status == null || !Set.of(0, 1).contains(status)) return Result.fail("账号状态不正确");
        CompUser target = userMapper.selectById(id);
        if (target == null) return Result.fail("账号不存在");
        if (Objects.equals(id, UserContext.userId()) && status == 0) {
            return Result.fail("不能停用当前登录账号");
        }
        if ("SYS_ADMIN".equals(target.getUserType()) && status == 0) {
            long otherActiveAdmins = userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                    .eq(CompUser::getUserType, "SYS_ADMIN")
                    .eq(CompUser::getStatus, 1)
                    .ne(CompUser::getId, id));
            if (otherActiveAdmins == 0) return Result.fail("系统必须保留至少一个启用的系统管理员");
        }
        CompUser user = new CompUser();
        user.setId(id);
        user.setStatus(status);
        userMapper.updateById(user);
        workflowService.record(status == 1 ? "启用账号" : "停用账号", "USER", id,
                "账号：" + target.getUsername());
        return Result.ok();
    }

    public Result<Map<String, String>> resetPwd(Long id) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以重置密码");
        CompUser existing = id == null ? null : userMapper.selectById(id);
        if (existing == null) return Result.fail("账号不存在");
        String temporaryPassword = passwordService.temporaryPassword();
        CompUser user = new CompUser();
        user.setId(id);
        user.setPassword(passwordService.encode(temporaryPassword));
        user.setTokenVersion((existing.getTokenVersion() == null ? 0 : existing.getTokenVersion()) + 1);
        userMapper.updateById(user);
        workflowService.record("重置账号密码", "USER", id,
                "账号：" + existing.getUsername() + "；旧 JWT 已失效");
        return Result.ok(Map.of("temporaryPassword", temporaryPassword));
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

    public Result<PageResult<Map<String, Object>>> logsPage(int page, int size) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail("仅系统管理员可以查看操作日志");
        Page<CompAuditLog> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        logMapper.selectPage(paging, new LambdaQueryWrapper<CompAuditLog>()
                .orderByDesc(CompAuditLog::getId));
        Set<Long> userIds = paging.getRecords().stream().map(CompAuditLog::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CompUser> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(CompUser::getId, user -> user));
        List<Map<String, Object>> rows = paging.getRecords().stream().map(log -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", log.getId());
            row.put("action", log.getAction());
            row.put("bizType", log.getBizType());
            row.put("detail", log.getDetail());
            row.put("createTime", log.getCreateTime());
            CompUser user = users.get(log.getUserId());
            row.put("userName", user == null ? "" : user.getRealName());
            return row;
        }).toList();
        return Result.ok(PageResult.of(rows, paging));
    }
}
