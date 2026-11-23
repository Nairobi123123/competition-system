package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompAward;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompCreditRuleMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompetitionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AwardServiceTest {

    @Mock
    private CompAwardMapper awardMapper;
    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompReviewTaskMapper reviewTaskMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private CompetitionMapper competitionMapper;
    @Mock
    private CompCreditRuleMapper creditRuleMapper;
    @Mock
    private WorkflowService workflowService;
    @Mock
    private CompTeamMemberMapper memberMapper;
    @Mock
    private CompCreditAppMapper creditAppMapper;
    @Mock
    private RuleVersionService ruleVersionService;
    @InjectMocks
    private AwardService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void newlyRegisteredAwardMustWaitForCollegeReview() {
        loginSchoolAdmin();
        CompAward award = new CompAward();
        award.setTeamId(9L);
        award.setAwardLevel("国家级一等奖");
        award.setCertificatePath("/uploads/certificates/award.pdf");

        when(creditRuleMapper.selectCount(any())).thenReturn(1L);
        when(teamMapper.selectByIdForUpdate(9L)).thenReturn(approvedTeam());
        when(ruleVersionService.teamRule(3L, null)).thenReturn(rule(1));
        CompReviewTask completed = new CompReviewTask();
        completed.setStatus("COMPLETED");
        completed.setScore(new BigDecimal("90"));
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(completed));
        when(awardMapper.selectOne(any())).thenReturn(null);
        when(memberMapper.selectList(any())).thenReturn(acceptedMembers());

        Result<CompAward> result = service.create(award);
        ArgumentCaptor<CompAward> captor = ArgumentCaptor.forClass(CompAward.class);
        verify(awardMapper).insert(captor.capture());

        assertEquals(200, result.getCode());
        assertEquals("PENDING_COLLEGE", captor.getValue().getStatus());
        verify(workflowService).notify(eq(1L), eq("获奖信息已登记"), anyString(), eq("AWARD"), any());
        verify(workflowService).notify(eq(2L), eq("获奖信息已登记"), anyString(), eq("AWARD"), any());
        verify(creditAppMapper, never()).insert(any());
    }

    @Test
    void collegeApprovalDirectlyCompletesAwardAndNotifiesEveryAcceptedMember() {
        loginCollegeAdmin();
        CompAward award = pendingCollegeAward();

        Result<?> result = service.auditCollege(5L, Map.of("pass", "true", "note", "证书真实"));

        assertEquals(200, result.getCode());
        assertEquals("APPROVED", award.getStatus());
        assertEquals("证书真实", award.getAuditNote());
        verify(workflowService).notify(eq(1L), eq("获奖认定通过"), anyString(), eq("AWARD"), eq(5L));
        verify(workflowService).notify(eq(2L), eq("获奖认定通过"), anyString(), eq("AWARD"), eq(5L));
        verify(workflowService).notify(eq(10L), eq("指导成果认定通过"), anyString(), eq("AWARD"), eq(5L));
        verify(workflowService, never()).notifyRole(eq("SCHOOL_ADMIN"), any(), anyString(), anyString(), anyString(), any());
        verify(creditAppMapper, never()).insert(any());
    }

    @Test
    void collegeRejectionReturnsAwardForCorrectionAndNotifiesEveryAcceptedMember() {
        loginCollegeAdmin();
        CompAward award = pendingCollegeAward();

        Result<?> result = service.auditCollege(5L, Map.of("pass", "false", "note", "证书不清晰"));

        assertEquals(200, result.getCode());
        assertEquals("REJECTED", award.getStatus());
        assertEquals("证书不清晰", award.getAuditNote());
        verify(workflowService).notify(eq(1L), eq("获奖核验被驳回"), anyString(), eq("AWARD"), eq(5L));
        verify(workflowService).notify(eq(2L), eq("获奖核验被驳回"), anyString(), eq("AWARD"), eq(5L));
        verify(workflowService, never()).notify(eq(10L), anyString(), anyString(), anyString(), any());
    }

    private CompAward pendingCollegeAward() {
        CompAward award = new CompAward();
        award.setId(5L);
        award.setTeamId(9L);
        award.setStatus("PENDING_COLLEGE");
        when(awardMapper.selectByIdForUpdate(5L)).thenReturn(award);
        when(teamMapper.selectById(9L)).thenReturn(approvedTeam());
        when(userMapper.selectById(20L)).thenReturn(collegeAdmin());
        when(memberMapper.selectList(any())).thenReturn(acceptedMembers());
        return award;
    }

    private CompTeam approvedTeam() {
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setLeaderId(1L);
        team.setTeacherId(10L);
        team.setCollegeId(1L);
        team.setEditionId(3L);
        team.setStatus("RECOMMENDED");
        return team;
    }

    private RuleVersionService.RuleSnapshot rule(int reviewExpertCount) {
        return new RuleVersionService.RuleSnapshot(
                1L, 1, false, 0, 1, 1, 3, reviewExpertCount, null,
                java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), java.util.Map.of()
        );
    }

    private void loginSchoolAdmin() {
        UserContext.set(new UserContext.LoginUser(30L, "s001", "测试管理员", "SCHOOL_ADMIN", null));
    }

    private void loginCollegeAdmin() {
        UserContext.set(new UserContext.LoginUser(20L, "c001", "学院管理员", "COLLEGE_ADMIN", null));
    }

    private CompUser collegeAdmin() {
        CompUser user = new CompUser();
        user.setId(20L);
        user.setCollegeId(1L);
        user.setUserType("COLLEGE_ADMIN");
        return user;
    }

    private List<CompTeamMember> acceptedMembers() {
        return List.of(acceptedMember(1L), acceptedMember(2L));
    }

    private CompTeamMember acceptedMember(Long userId) {
        CompTeamMember member = new CompTeamMember();
        member.setTeamId(9L);
        member.setUserId(userId);
        member.setStatus("ACCEPTED");
        return member;
    }
}
