package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompCompetitionCategory;
import com.comp.mapper.CompCompetitionCategoryMapper;
import com.comp.mapper.CompetitionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompetitionCategoryServiceTest {

    @Mock
    private CompCompetitionCategoryMapper categoryMapper;
    @Mock
    private CompetitionMapper competitionMapper;
    @Mock
    private WorkflowService workflowService;
    @InjectMocks
    private CompetitionCategoryService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void cannotDisableLastEnabledCategory() {
        loginSystemAdmin();
        CompCompetitionCategory category = category(1L, "学科专业", 1);
        when(categoryMapper.selectByIdForUpdate(1L)).thenReturn(category);
        when(categoryMapper.selectCount(any())).thenReturn(0L);

        Result<?> result = service.toggle(1L, false);

        assertEquals(400, result.getCode());
        assertEquals("系统必须保留至少一个启用的竞赛类别", result.getMsg());
        verify(categoryMapper, never()).updateById(any());
    }

    @Test
    void renameSynchronizesHistoricalCompetitions() {
        loginSystemAdmin();
        CompCompetitionCategory category = category(1L, "创新创业", 1);
        when(categoryMapper.selectByIdForUpdate(1L)).thenReturn(category);
        when(categoryMapper.selectCount(any())).thenReturn(0L);

        Result<?> result = service.update(1L, Map.of("name", "创新创业类", "sortOrder", 5));

        assertEquals(200, result.getCode());
        assertEquals("创新创业类", category.getName());
        verify(competitionMapper).updateCategoryName("创新创业", "创新创业类");
        verify(categoryMapper).updateById(category);
        verify(workflowService).record(eq("修改竞赛类别"), eq("CATEGORY"), eq(1L), any());
    }

    @Test
    void duplicateCategoryNameIsRejected() {
        loginSystemAdmin();
        when(categoryMapper.selectCount(any())).thenReturn(1L);

        Result<?> result = service.create(Map.of("name", "学科专业", "sortOrder", 10));

        assertEquals(400, result.getCode());
        assertEquals("竞赛类别名称已存在", result.getMsg());
        verify(categoryMapper, never()).insert(any());
    }

    @Test
    void disabledCategoryCannotBeUsedByCompetition() {
        when(categoryMapper.selectCount(any())).thenReturn(0L);

        String error = service.validationError("已停用类别");

        assertEquals("竞赛类别不存在或已停用，请由系统管理员配置", error);
    }

    private CompCompetitionCategory category(Long id, String name, int enabled) {
        CompCompetitionCategory category = new CompCompetitionCategory();
        category.setId(id);
        category.setName(name);
        category.setEnabled(enabled);
        category.setSortOrder(10);
        return category;
    }

    private void loginSystemAdmin() {
        UserContext.set(new UserContext.LoginUser(
                50L, "admin", "系统管理员", "SYS_ADMIN", null));
    }
}
