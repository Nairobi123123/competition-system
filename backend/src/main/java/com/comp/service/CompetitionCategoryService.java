package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompCompetitionCategory;
import com.comp.entity.Competition;
import com.comp.mapper.CompCompetitionCategoryMapper;
import com.comp.mapper.CompetitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class CompetitionCategoryService {

    private final CompCompetitionCategoryMapper categoryMapper;
    private final CompetitionMapper competitionMapper;
    private final WorkflowService workflowService;

    public Result<List<Map<String, Object>>> listAll() {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail(403, "仅系统管理员可以维护竞赛类别");
        return Result.ok(categoryMapper.selectList(new LambdaQueryWrapper<CompCompetitionCategory>()
                        .orderByAsc(CompCompetitionCategory::getSortOrder)
                        .orderByAsc(CompCompetitionCategory::getId))
                .stream().map(this::toRow).toList());
    }

    public List<CompCompetitionCategory> enabledCategories() {
        return categoryMapper.selectList(new LambdaQueryWrapper<CompCompetitionCategory>()
                .eq(CompCompetitionCategory::getEnabled, 1)
                .orderByAsc(CompCompetitionCategory::getSortOrder)
                .orderByAsc(CompCompetitionCategory::getId));
    }

    @Transactional
    public Result<?> create(Map<String, Object> body) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail(403, "仅系统管理员可以新增竞赛类别");
        String name = normalizedName(body.get("name"));
        String error = validateName(name);
        if (error != null) return Result.fail(error);
        if (nameExists(name, null)) return Result.fail("竞赛类别名称已存在");

        CompCompetitionCategory category = new CompCompetitionCategory();
        category.setName(name);
        category.setEnabled(1);
        category.setSortOrder(sortOrder(body.get("sortOrder"), nextSortOrder()));
        category.setCreateTime(LocalDateTime.now());
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.insert(category);
        workflowService.record("新增竞赛类别", "CATEGORY", category.getId(),
                "新增竞赛类别：" + name);
        return Result.ok(category);
    }

    @Transactional
    public Result<?> update(Long id, Map<String, Object> body) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail(403, "仅系统管理员可以修改竞赛类别");
        CompCompetitionCategory category = categoryMapper.selectByIdForUpdate(id);
        if (category == null) return Result.fail("竞赛类别不存在");
        String name = normalizedName(body.get("name"));
        String error = validateName(name);
        if (error != null) return Result.fail(error);
        if (nameExists(name, id)) return Result.fail("竞赛类别名称已存在");

        String oldName = category.getName();
        if (!Objects.equals(oldName, name)) {
            competitionMapper.updateCategoryName(oldName, name);
        }
        category.setName(name);
        category.setSortOrder(sortOrder(body.get("sortOrder"), category.getSortOrder()));
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(category);
        workflowService.record("修改竞赛类别", "CATEGORY", id,
                "竞赛类别由“" + oldName + "”修改为“" + name + "”");
        return Result.ok(category);
    }

    @Transactional
    public Result<?> toggle(Long id, boolean enabled) {
        if (!UserContext.is("SYS_ADMIN")) return Result.fail(403, "仅系统管理员可以启停竞赛类别");
        CompCompetitionCategory category = categoryMapper.selectByIdForUpdate(id);
        if (category == null) return Result.fail("竞赛类别不存在");
        if (!enabled) {
            long otherEnabled = categoryMapper.selectCount(new LambdaQueryWrapper<CompCompetitionCategory>()
                    .eq(CompCompetitionCategory::getEnabled, 1)
                    .ne(CompCompetitionCategory::getId, id));
            if (otherEnabled == 0) return Result.fail("系统必须保留至少一个启用的竞赛类别");
        }
        category.setEnabled(enabled ? 1 : 0);
        category.setUpdateTime(LocalDateTime.now());
        categoryMapper.updateById(category);
        workflowService.record(enabled ? "启用竞赛类别" : "停用竞赛类别", "CATEGORY", id,
                category.getName());
        return Result.ok();
    }

    public String validationError(String categoryName) {
        String name = normalizedName(categoryName);
        String error = validateName(name);
        if (error != null) return error;
        long enabled = categoryMapper.selectCount(new LambdaQueryWrapper<CompCompetitionCategory>()
                .eq(CompCompetitionCategory::getName, name)
                .eq(CompCompetitionCategory::getEnabled, 1));
        return enabled == 0 ? "竞赛类别不存在或已停用，请由系统管理员配置" : null;
    }

    private Map<String, Object> toRow(CompCompetitionCategory category) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", category.getId());
        row.put("name", category.getName());
        row.put("enabled", category.getEnabled());
        row.put("sortOrder", category.getSortOrder());
        row.put("usageCount", competitionMapper.selectCount(new LambdaQueryWrapper<Competition>()
                .eq(Competition::getCategory, category.getName())));
        row.put("createTime", category.getCreateTime());
        row.put("updateTime", category.getUpdateTime());
        return row;
    }

    private boolean nameExists(String name, Long excludeId) {
        return categoryMapper.selectCount(new LambdaQueryWrapper<CompCompetitionCategory>()
                .eq(CompCompetitionCategory::getName, name)
                .ne(excludeId != null, CompCompetitionCategory::getId, excludeId)) > 0;
    }

    private int nextSortOrder() {
        CompCompetitionCategory last = categoryMapper.selectOne(
                new LambdaQueryWrapper<CompCompetitionCategory>()
                        .orderByDesc(CompCompetitionCategory::getSortOrder)
                        .orderByDesc(CompCompetitionCategory::getId)
                        .last("limit 1"));
        return last == null || last.getSortOrder() == null ? 10 : last.getSortOrder() + 10;
    }

    private int sortOrder(Object value, Integer fallback) {
        if (value == null) return fallback == null ? 100 : fallback;
        try {
            int parsed = Integer.parseInt(value.toString());
            return Math.max(1, Math.min(parsed, 9999));
        } catch (NumberFormatException exception) {
            return fallback == null ? 100 : fallback;
        }
    }

    private String normalizedName(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private String validateName(String name) {
        if (name.isBlank()) return "请填写竞赛类别名称";
        if (name.length() < 2 || name.length() > 32) return "竞赛类别名称应为 2 至 32 个字符";
        return null;
    }
}
