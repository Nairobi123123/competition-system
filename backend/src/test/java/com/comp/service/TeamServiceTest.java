package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.entity.CompWork;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompWorkMapper;
import com.comp.mapper.CompetitionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompTeamMemberMapper memberMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompWorkMapper workMapper;
    @Mock
    private CompReviewTaskMapper reviewTaskMapper;
    @Mock
    private CompAwardMapper awardMapper;
    @Mock
    private CompFundAppMapper fundMapper;
    @Mock
    private CompCollegeMapper collegeMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private RuleVersionService ruleVersionService;
    @Mock
    private WorkflowService workflowService;
    @Mock
    private CompetitionMapper competitionMapper;
    @Mock
    private TeamAccessService teamAccessService;
    @InjectMocks
    private TeamService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void invitedMemberMustAcceptBeforeTeacherIsNotified() {
        loginStudent(1L, 1L);
        when(userMapper.selectByIdForUpdate(1L)).thenReturn(student(1L, 1L));
        when(userMapper.selectById(10L)).thenReturn(teacher(10L));
        when(userMapper.selectById(2L)).thenReturn(student(2L, 1L));
        when(editionMapper.selectById(2L)).thenReturn(teamEdition());
        when(ruleVersionService.currentRule(2L)).thenReturn(defaultRule());
        when(memberMapper.selectList(any())).thenReturn(List.of());
        when(memberMapper.selectCount(any())).thenReturn(1L, 1L);
        doAnswer(invocation -> {
            CompTeam team = invocation.getArgument(0);
            team.setId(99L);
            return 1;
        }).when(teamMapper).insert(any());

        Result<Map<String, Object>> result = service.create(Map.of(
                "editionId", 2,
                "teamName", "测试队伍",
                "teacherId", 10,
                "memberIds", List.of(2)
        ));

        assertEquals(200, result.getCode());
        CompTeam team = (CompTeam) result.getData().get("team");
        assertEquals("PENDING_MEMBER", team.getStatus());
        ArgumentCaptor<CompTeamMember> captor = ArgumentCaptor.forClass(CompTeamMember.class);
        verify(memberMapper, times(2)).insert(captor.capture());
        assertEquals("LEADER", captor.getAllValues().get(0).getRoleInTeam());
        assertEquals("ACCEPTED", captor.getAllValues().get(0).getStatus());
        assertEquals("PENDING", captor.getAllValues().get(1).getStatus());
        verify(workflowService, never()).notify(eq(10L), anyString(), anyString(), eq("REG"), eq(99L));
    }

    @Test
    void teacherCannotConfirmWhileAnyInvitationIsPending() {
        UserContext.set(new UserContext.LoginUser(10L, "t001", "教师", "TEACHER", 1L));
        CompTeam team = new CompTeam();
        team.setId(99L);
        team.setEditionId(2L);
        team.setTeacherId(10L);
        team.setStatus("PENDING_TEACHER");
        when(teamMapper.selectByIdForUpdate(99L)).thenReturn(team);
        when(editionMapper.selectById(2L)).thenReturn(teamEdition());
        when(memberMapper.selectCount(any())).thenReturn(1L);

        Result<?> result = service.confirmTeacher(99L, Map.of("agree", "true"));

        assertEquals(400, result.getCode());
        assertEquals("仍有成员未接受邀请", result.getMsg());
    }

    @Test
    void schoolCannotRecommendBeforeWorkIsSubmitted() {
        loginSchoolAdmin();
        CompTeam team = approvedTeam();
        stubRecommendation(team);
        when(workMapper.selectOne(any())).thenReturn(null);
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of());
        when(ruleVersionService.teamRule(2L, 7L)).thenReturn(defaultRule());

        Result<?> result = service.recommend(99L, Map.of("ok", "true"));

        assertEquals(400, result.getCode());
        assertEquals("作品尚未提交，不能进行校级推荐", result.getMsg());
        verify(teamMapper, never()).updateById(any());
    }

    @Test
    void schoolCannotRecommendBeforeAllRequiredReviewsComplete() {
        loginSchoolAdmin();
        CompTeam team = approvedTeam();
        stubRecommendation(team);
        when(workMapper.selectOne(any())).thenReturn(submittedWork());
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(
                reviewTask("COMPLETED"),
                reviewTask("PENDING")
        ));
        when(ruleVersionService.teamRule(2L, 7L)).thenReturn(defaultRule());

        Result<?> result = service.recommend(99L, Map.of("ok", "true"));

        assertEquals(400, result.getCode());
        assertEquals("专家评审尚未完成（已完成 1 / 需要 2）", result.getMsg());
        verify(teamMapper, never()).updateById(any());
    }

    @Test
    void schoolCanRecommendAfterAllRequiredReviewsComplete() {
        loginSchoolAdmin();
        CompTeam team = approvedTeam();
        stubRecommendation(team);
        when(workMapper.selectOne(any())).thenReturn(submittedWork());
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(
                reviewTask("COMPLETED"),
                reviewTask("COMPLETED")
        ));
        when(ruleVersionService.teamRule(2L, 7L)).thenReturn(defaultRule());

        Result<?> result = service.recommend(99L, Map.of("ok", "true"));

        assertEquals(200, result.getCode());
        assertEquals("RECOMMENDED", team.getStatus());
        verify(teamMapper).updateById(team);
    }

    private CompEdition teamEdition() {
        CompEdition edition = new CompEdition();
        edition.setId(2L);
        edition.setIsTeam(1);
        edition.setMinTeamSize(2);
        edition.setMaxTeamSize(3);
        edition.setStatus("REGISTERING");
        return edition;
    }

    private RuleVersionService.RuleSnapshot defaultRule() {
        return new RuleVersionService.RuleSnapshot(
                1L, 1, false, 0, 1, 2, 3, 2, null,
                Set.of(), Set.of(), Set.of(), Map.of()
        );
    }

    private CompUser student(Long id, Long collegeId) {
        CompUser user = new CompUser();
        user.setId(id);
        user.setUsername("202300" + id);
        user.setRealName("学生" + id);
        user.setUserType("STUDENT");
        user.setStatus(1);
        user.setCollegeId(collegeId);
        return user;
    }

    private CompUser teacher(Long id) {
        CompUser user = new CompUser();
        user.setId(id);
        user.setUsername("t001");
        user.setRealName("教师");
        user.setUserType("TEACHER");
        user.setStatus(1);
        return user;
    }

    private CompTeam approvedTeam() {
        CompTeam team = new CompTeam();
        team.setId(99L);
        team.setEditionId(2L);
        team.setRuleVersionId(7L);
        team.setTeacherId(10L);
        team.setCollegeId(1L);
        team.setLeaderId(1L);
        team.setTeamName("流程测试队");
        team.setStatus("APPROVED");
        return team;
    }

    private void stubRecommendation(CompTeam team) {
        when(teamMapper.selectById(99L)).thenReturn(team);
        when(editionMapper.selectByIdForUpdate(2L)).thenReturn(teamEdition());
        when(teamMapper.selectByIdForUpdate(99L)).thenReturn(team);
    }

    private CompWork submittedWork() {
        CompWork work = new CompWork();
        work.setTeamId(99L);
        work.setWorkTitle("流程测试作品");
        work.setFilePath("works/flow-test.pdf");
        return work;
    }

    private CompReviewTask reviewTask(String status) {
        CompReviewTask task = new CompReviewTask();
        task.setTeamId(99L);
        task.setStatus(status);
        return task;
    }

    private void loginStudent(Long id, Long collegeId) {
        UserContext.set(new UserContext.LoginUser(id, "202300" + id, "学生" + id, "STUDENT", collegeId));
    }

    private void loginSchoolAdmin() {
        UserContext.set(new UserContext.LoginUser(
                30L, "s001", "学校管理员", "SCHOOL_ADMIN", null));
    }
}
