package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.CollegeRequest;
import com.comp.dto.MajorRequest;
import com.comp.entity.CompCollege;
import com.comp.entity.CompEditionQuota;
import com.comp.entity.CompEditionScope;
import com.comp.entity.CompMajor;
import com.comp.entity.CompNoticeTarget;
import com.comp.entity.CompSystemConfig;
import com.comp.entity.CompTeam;
import com.comp.entity.CompUser;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompEditionQuotaMapper;
import com.comp.mapper.CompEditionScopeMapper;
import com.comp.mapper.CompMajorMapper;
import com.comp.mapper.CompNoticeTargetMapper;
import com.comp.mapper.CompSystemConfigMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class OrgService {

    private static final String SCHOOL_NAME_KEY = "school_name";
    private final CompSystemConfigMapper configMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompMajorMapper majorMapper;
    private final CompUserMapper userMapper;
    private final CompTeamMapper teamMapper;
    private final CompEditionQuotaMapper quotaMapper;
    private final CompEditionScopeMapper scopeMapper;
    private final CompNoticeTargetMapper noticeTargetMapper;
    private final WorkflowService workflowService;

    public Result<Map<String, Object>> school() {
        requireAdmin();
        return Result.ok(Map.of("name", schoolName()));
    }

    @Transactional
    public Result<?> updateSchool(Map<String, String> body) {
        requireAdmin();
        String name = body == null ? "" : trim(body.get("name"));
        if (name.isBlank() || name.length() > 128) {
            return Result.fail("学校名称不能为空且不能超过 128 个字符");
        }
        CompSystemConfig config = configMapper.selectById(SCHOOL_NAME_KEY);
        if (config == null) {
            config = new CompSystemConfig();
            config.setConfigKey(SCHOOL_NAME_KEY);
            config.setConfigValue(name);
            config.setUpdateTime(LocalDateTime.now());
            configMapper.insert(config);
        } else {
            config.setConfigValue(name);
            config.setUpdateTime(LocalDateTime.now());
            configMapper.updateById(config);
        }
        workflowService.record("修改学校名称", "ORG", null, "学校名称修改为：" + name);
        return Result.ok(Map.of("name", name));
    }

    public Result<List<Map<String, Object>>> org() {
        requireAdmin();
        List<CompCollege> colleges = collegeMapper.selectList(
                new LambdaQueryWrapper<CompCollege>()
                        .orderByAsc(CompCollege::getEnabled)
                        .orderByAsc(CompCollege::getId));
        List<CompMajor> majors = majorMapper.selectList(
                new LambdaQueryWrapper<CompMajor>()
                        .orderByAsc(CompMajor::getCollegeId)
                        .orderByAsc(CompMajor::getEnabled)
                        .orderByAsc(CompMajor::getId));
        Map<Long, List<Map<String, Object>>> majorsByCollege = new LinkedHashMap<>();
        for (CompMajor major : majors) {
            majorsByCollege.computeIfAbsent(major.getCollegeId(), ignored -> new ArrayList<>())
                    .add(majorMap(major));
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompCollege college : colleges) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", college.getId());
            row.put("name", college.getName());
            row.put("shortName", college.getShortName());
            row.put("dean", college.getDean());
            row.put("enabled", college.getEnabled());
            row.put("majors", majorsByCollege.getOrDefault(college.getId(), List.of()));
            result.add(row);
        }
        return Result.ok(result);
    }

    @Transactional
    public Result<?> saveCollege(Long id, CollegeRequest request) {
        requireAdmin();
        String name = request == null ? "" : trim(request.name());
        if (name.isBlank() || name.length() > 64) {
            return Result.fail("学院名称不能为空且不能超过 64 个字符");
        }
        String shortName = trim(request.shortName());
        String dean = trim(request.dean());
        if (shortName.length() > 32 || dean.length() > 32) {
            return Result.fail("学院简称和负责人不能超过 32 个字符");
        }
        long duplicate = collegeMapper.selectCount(new LambdaQueryWrapper<CompCollege>()
                .eq(CompCollege::getName, name)
                .ne(id != null, CompCollege::getId, id));
        if (duplicate > 0) return Result.fail("学院名称已存在");

        CompCollege college = id == null ? new CompCollege() : collegeMapper.selectById(id);
        if (college == null) return Result.fail("学院不存在");
        college.setName(name);
        college.setShortName(shortName.isBlank() ? null : shortName);
        college.setDean(dean.isBlank() ? null : dean);
        college.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        if (id == null) {
            college.setCreateTime(LocalDateTime.now());
            collegeMapper.insert(college);
        } else {
            collegeMapper.updateById(college);
        }
        workflowService.record(id == null ? "新增学院" : "修改学院", "ORG", college.getId(), name);
        return Result.ok(collegeMap(college));
    }

    @Transactional
    public Result<?> toggleCollege(Long id, boolean enabled) {
        requireAdmin();
        CompCollege college = collegeMapper.selectById(id);
        if (college == null) return Result.fail("学院不存在");
        college.setEnabled(enabled ? 1 : 0);
        collegeMapper.updateById(college);
        workflowService.record(enabled ? "启用学院" : "停用学院", "ORG", id, college.getName());
        return Result.ok();
    }

    @Transactional
    public Result<?> deleteCollege(Long id) {
        requireAdmin();
        CompCollege college = collegeMapper.selectById(id);
        if (college == null) return Result.fail("学院不存在");
        if (college.getEnabled() != null && college.getEnabled() == 1) {
            return Result.fail("请先停用学院再删除");
        }
        String collegeId = String.valueOf(id);
        boolean referenced = majorMapper.selectCount(new LambdaQueryWrapper<CompMajor>()
                .eq(CompMajor::getCollegeId, id)) > 0
                || userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getCollegeId, id)) > 0
                || teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getCollegeId, id)) > 0
                || quotaMapper.selectCount(new LambdaQueryWrapper<CompEditionQuota>()
                .eq(CompEditionQuota::getCollegeId, id)) > 0
                || scopeMapper.selectCount(new LambdaQueryWrapper<CompEditionScope>()
                .eq(CompEditionScope::getScopeType, "COLLEGE")
                .eq(CompEditionScope::getScopeValue, collegeId)) > 0
                || noticeTargetMapper.selectCount(new LambdaQueryWrapper<CompNoticeTarget>()
                .eq(CompNoticeTarget::getTargetType, "COLLEGE")
                .eq(CompNoticeTarget::getTargetValue, collegeId)) > 0;
        if (referenced) return Result.fail("学院已被专业或业务数据引用，只能停用");
        collegeMapper.deleteById(id);
        workflowService.record("删除学院", "ORG", id, college.getName());
        return Result.ok();
    }

    @Transactional
    public Result<?> saveMajor(Long id, MajorRequest request) {
        requireAdmin();
        if (request == null || request.collegeId() == null) return Result.fail("请选择所属学院");
        String name = trim(request.name());
        if (name.isBlank() || name.length() > 64) {
            return Result.fail("专业名称不能为空且不能超过 64 个字符");
        }
        CompCollege college = collegeMapper.selectById(request.collegeId());
        if (college == null) return Result.fail("所属学院不存在");
        long duplicate = majorMapper.selectCount(new LambdaQueryWrapper<CompMajor>()
                .eq(CompMajor::getCollegeId, request.collegeId())
                .eq(CompMajor::getName, name)
                .eq(CompMajor::getEnabled, 1)
                .ne(id != null, CompMajor::getId, id));
        if (duplicate > 0) return Result.fail("该学院下已存在同名专业");

        CompMajor major = id == null ? new CompMajor() : majorMapper.selectById(id);
        if (major == null) return Result.fail("专业不存在");
        String oldName = major.getName();
        Long oldCollegeId = major.getCollegeId();
        if (id != null && !Objects.equals(oldName, name)
                && (scopeMapper.selectCount(new LambdaQueryWrapper<CompEditionScope>()
                .eq(CompEditionScope::getScopeType, "MAJOR")
                .eq(CompEditionScope::getScopeValue, oldName)) > 0
                || noticeTargetMapper.selectCount(new LambdaQueryWrapper<CompNoticeTarget>()
                .eq(CompNoticeTarget::getTargetType, "MAJOR")
                .eq(CompNoticeTarget::getTargetValue, oldName)) > 0)) {
            return Result.fail("专业已用于资格范围或通知范围，不能直接改名，请新建专业后调整配置");
        }
        if (id != null && !Objects.equals(oldCollegeId, request.collegeId())
                && userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getMajorId, id)) > 0) {
            return Result.fail("专业已有学生引用，不能更换所属学院，请新建专业后调整学生");
        }
        major.setCollegeId(request.collegeId());
        major.setName(name);
        major.setEnabled(request.enabled() == null || request.enabled() ? 1 : 0);
        if (id == null) {
            major.setCreateTime(LocalDateTime.now());
            majorMapper.insert(major);
        } else {
            majorMapper.updateById(major);
            if (!Objects.equals(oldName, name) || !Objects.equals(oldCollegeId, major.getCollegeId())) {
                userMapper.update(null, new LambdaUpdateWrapper<CompUser>()
                        .eq(CompUser::getMajorId, id)
                        .set(CompUser::getMajor, name)
                        .set(!Objects.equals(oldCollegeId, major.getCollegeId()),
                                CompUser::getCollegeId, major.getCollegeId()));
            }
        }
        workflowService.record(id == null ? "新增专业" : "修改专业", "ORG", major.getId(), name);
        return Result.ok(majorMap(major));
    }

    @Transactional
    public Result<?> toggleMajor(Long id, boolean enabled) {
        requireAdmin();
        CompMajor major = majorMapper.selectById(id);
        if (major == null) return Result.fail("专业不存在");
        if (enabled && !Objects.equals(major.getEnabled(), 1)) {
            long duplicate = majorMapper.selectCount(new LambdaQueryWrapper<CompMajor>()
                    .eq(CompMajor::getCollegeId, major.getCollegeId())
                    .eq(CompMajor::getName, major.getName())
                    .eq(CompMajor::getEnabled, 1)
                    .ne(CompMajor::getId, id));
            if (duplicate > 0) return Result.fail("该学院下已存在启用的同名专业");
        }
        major.setEnabled(enabled ? 1 : 0);
        majorMapper.updateById(major);
        workflowService.record(enabled ? "启用专业" : "停用专业", "ORG", id, major.getName());
        return Result.ok();
    }

    @Transactional
    public Result<?> deleteMajor(Long id) {
        requireAdmin();
        CompMajor major = majorMapper.selectById(id);
        if (major == null) return Result.fail("专业不存在");
        if (major.getEnabled() != null && major.getEnabled() == 1) {
            return Result.fail("请先停用专业再删除");
        }
        long referenced = userMapper.selectCount(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getMajorId, id)
                .or(wrapper -> wrapper.eq(CompUser::getCollegeId, major.getCollegeId())
                        .eq(CompUser::getMajor, major.getName())));
        if (referenced > 0) return Result.fail("专业已被学生账号引用，只能停用");
        majorMapper.deleteById(id);
        workflowService.record("删除专业", "ORG", id, major.getName());
        return Result.ok();
    }

    public String schoolName() {
        CompSystemConfig config = configMapper.selectById(SCHOOL_NAME_KEY);
        return config == null || config.getConfigValue() == null || config.getConfigValue().isBlank()
                ? "当前学校" : config.getConfigValue();
    }

    private Map<String, Object> collegeMap(CompCollege college) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", college.getId());
        row.put("name", college.getName());
        row.put("shortName", college.getShortName());
        row.put("dean", college.getDean());
        row.put("enabled", college.getEnabled());
        return row;
    }

    private Map<String, Object> majorMap(CompMajor major) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", major.getId());
        row.put("collegeId", major.getCollegeId());
        row.put("name", major.getName());
        row.put("enabled", major.getEnabled());
        return row;
    }

    private void requireAdmin() {
        if (!UserContext.is("SYS_ADMIN")) {
            throw new SecurityException("仅系统管理员可以维护组织架构");
        }
    }

    private String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
