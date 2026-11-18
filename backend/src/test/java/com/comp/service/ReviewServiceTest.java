package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompUser;
import com.comp.entity.CompWork;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompWorkMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private CompReviewTaskMapper reviewMapper;
    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompWorkMapper workMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private WorkflowService workflowService;
    @Mock
    private RuleVersionService ruleVersionService;
    @InjectMocks
    private ReviewService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void allowsSecondExpertWhenEditionRequiresTwo() {
        loginSchoolAdmin();
        stubTeamAndWork(9L, 10L);
        when(userMapper.selectById(40L)).thenReturn(expert(40L));
        when(ruleVersionService.teamRule(2L, null)).thenReturn(rule(2));
        when(reviewMapper.selectList(any())).thenReturn(List.of());
        when(reviewMapper.selectOne(any())).thenReturn(null);

        Result<?> result = service.assign(Map.of("teamId", 9, "expertId", 40));

        assertEquals(200, result.getCode());
        verify(reviewMapper).insert(any());
    }

    @Test
    void rejectsExpertWhenConfiguredCountAlreadyAssigned() {
        loginSchoolAdmin();
        stubTeamAndWork(9L, 10L);
        when(userMapper.selectById(40L)).thenReturn(expert(40L));
        when(ruleVersionService.teamRule(2L, null)).thenReturn(rule(2));
        when(reviewMapper.selectList(any())).thenReturn(List.of(
                task(40L, "PENDING"),
                task(41L, "COMPLETED")
        ));

        Result<?> result = service.assign(Map.of("teamId", 9, "expertId", 40));

        assertEquals(400, result.getCode());
        assertEquals("该作品已达到配置的评审专家人数", result.getMsg());
    }

    @Test
    void rejectsTeacherReviewingOwnTeam() {
        loginSchoolAdmin();
        stubTeamAndWork(9L, 40L);
        when(userMapper.selectById(40L)).thenReturn(expert(40L));

        Result<?> result = service.assign(Map.of("teamId", 9, "expertId", 40));

        assertEquals(400, result.getCode());
        assertEquals("指导教师不能评审自己指导的队伍", result.getMsg());
    }

    private void stubTeamAndWork(Long teamId, Long teacherId) {
        CompTeam team = new CompTeam();
        team.setId(teamId);
        team.setEditionId(2L);
        team.setTeacherId(teacherId);
        team.setStatus("APPROVED");
        CompWork work = new CompWork();
        work.setTeamId(teamId);
        work.setWorkTitle("测试作品");
        when(teamMapper.selectByIdForUpdate(teamId)).thenReturn(team);
        when(workMapper.selectOne(any())).thenReturn(work);
    }

    private CompUser expert(Long id) {
        CompUser user = new CompUser();
        user.setId(id);
        user.setRealName("专家" + id);
        user.setUserType("EXPERT");
        user.setStatus(1);
        return user;
    }

    private CompEdition edition(int reviewExpertCount) {
        CompEdition edition = new CompEdition();
        edition.setId(2L);
        edition.setReviewExpertCount(reviewExpertCount);
        return edition;
    }

    private RuleVersionService.RuleSnapshot rule(int reviewExpertCount) {
        return new RuleVersionService.RuleSnapshot(
                1L, 1, false, 0, 1, 1, 3, reviewExpertCount, null,
                java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), java.util.Map.of()
        );
    }

    private CompReviewTask task(Long expertId, String status) {
        CompReviewTask task = new CompReviewTask();
        task.setExpertId(expertId);
        task.setStatus(status);
        return task;
    }

    private void loginSchoolAdmin() {
        UserContext.set(new UserContext.LoginUser(30L, "s001", "管理员", "SCHOOL_ADMIN", null));
    }
}
