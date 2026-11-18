package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompAward;
import com.comp.entity.CompCreditApp;
import com.comp.entity.CompCreditRule;
import com.comp.entity.CompUser;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompCreditRuleMapper;
import com.comp.mapper.CompEditionMapper;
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
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditServiceTest {

    @Mock
    private CompCreditAppMapper creditMapper;
    @Mock
    private CompAwardMapper awardMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompTeamMemberMapper memberMapper;
    @Mock
    private CompCreditRuleMapper ruleMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private CompetitionMapper competitionMapper;
    @Mock
    private WorkflowService workflowService;
    @InjectMocks
    private CreditService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void rejectsAwardCreditWhenStudentIsNotTeamMember() {
        loginStudent();
        when(userMapper.selectByIdForUpdate(1L)).thenReturn(student());
        when(awardMapper.selectById(5L)).thenReturn(approvedAward());
        when(memberMapper.selectCount(any())).thenReturn(0L);

        Result<?> result = service.apply(5L);

        assertEquals(400, result.getCode());
        assertEquals("你不属于该获奖队伍", result.getMsg());
    }

    @Test
    void creditAmountAlwaysComesFromConfiguredRule() {
        loginStudent();
        when(userMapper.selectByIdForUpdate(1L)).thenReturn(student());
        when(awardMapper.selectById(5L)).thenReturn(approvedAward());
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(creditMapper.selectOne(any())).thenReturn(null);
        when(ruleMapper.selectOne(any())).thenReturn(rule("3.0"));
        when(creditMapper.selectList(any())).thenReturn(List.of());

        Result<?> result = service.apply(5L);
        ArgumentCaptor<CompCreditApp> captor = ArgumentCaptor.forClass(CompCreditApp.class);
        verify(creditMapper).insert(captor.capture());

        assertEquals(200, result.getCode());
        assertEquals(new BigDecimal("3.0"), captor.getValue().getCreditApply());
        assertEquals("PENDING_COLLEGE", captor.getValue().getStatus());
        assertNotEquals(new BigDecimal("99"), captor.getValue().getCreditApply());
    }

    @Test
    void rejectedCreditApplicationIsReusedInsteadOfDuplicated() {
        loginStudent();
        when(userMapper.selectByIdForUpdate(1L)).thenReturn(student());
        CompCreditApp rejected = new CompCreditApp();
        rejected.setId(7L);
        rejected.setAwardId(5L);
        rejected.setUserId(1L);
        rejected.setStatus("REJECTED");
        when(awardMapper.selectById(5L)).thenReturn(approvedAward());
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(creditMapper.selectOne(any())).thenReturn(rejected);
        when(ruleMapper.selectOne(any())).thenReturn(rule("3.0"));
        when(creditMapper.selectList(any())).thenReturn(List.of());

        Result<?> result = service.apply(5L);

        assertEquals(200, result.getCode());
        assertEquals(7L, rejected.getId());
        assertEquals("PENDING_COLLEGE", rejected.getStatus());
        verify(creditMapper).updateById(rejected);
        verify(creditMapper, org.mockito.Mockito.never()).insert(any());
    }

    @Test
    void pendingApplicationsCountTowardCreditLimit() {
        loginStudent();
        when(userMapper.selectByIdForUpdate(1L)).thenReturn(student());
        when(awardMapper.selectById(5L)).thenReturn(approvedAward());
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(creditMapper.selectOne(any())).thenReturn(null);
        when(ruleMapper.selectOne(any())).thenReturn(rule("3.0"));

        CompCreditApp firstPending = new CompCreditApp();
        firstPending.setStatus("PENDING_COLLEGE");
        firstPending.setCreditApply(new BigDecimal("7.0"));
        CompCreditApp secondPending = new CompCreditApp();
        secondPending.setStatus("PENDING_SCHOOL");
        secondPending.setCreditApply(new BigDecimal("7.0"));
        when(creditMapper.selectList(any())).thenReturn(List.of(firstPending, secondPending));

        Result<?> result = service.apply(5L);

        assertEquals(400, result.getCode());
        assertEquals("申请后将超过 15 学分认定上限", result.getMsg());
        verify(creditMapper, org.mockito.Mockito.never()).insert(any());
    }

    @Test
    @SuppressWarnings("unchecked")
    void externalCreditWithoutAwardOrTeamCanBeMapped() {
        CompUser student = student();
        student.setRealName("测试学生");
        student.setUsername("2023001");
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(student));

        CompCreditApp external = new CompCreditApp();
        external.setId(9L);
        external.setUserId(1L);
        external.setSourceType("EXTERNAL");
        external.setExternalCompetition("全国大学生英语竞赛");
        external.setExternalAwardLevel("省级一等奖");
        external.setCreditApply(new BigDecimal("2.5"));
        external.setStatus("PENDING_COLLEGE");

        List<java.util.Map<String, Object>> rows = ReflectionTestUtils.invokeMethod(
                service, "withNames", List.of(external));

        assertEquals(1, rows.size());
        assertEquals("全国大学生英语竞赛", rows.get(0).get("externalCompetition"));
        assertEquals("省级一等奖", rows.get(0).get("externalAwardLevel"));
    }

    private CompAward approvedAward() {
        CompAward award = new CompAward();
        award.setId(5L);
        award.setTeamId(9L);
        award.setAwardLevel("国家级一等奖");
        award.setStatus("APPROVED");
        return award;
    }

    private com.comp.entity.CompUser student() {
        com.comp.entity.CompUser student = new com.comp.entity.CompUser();
        student.setId(1L);
        student.setUserType("STUDENT");
        student.setStatus(1);
        return student;
    }

    private CompCreditRule rule(String value) {
        CompCreditRule rule = new CompCreditRule();
        rule.setAwardLevel("国家级一等奖");
        rule.setCreditValue(new BigDecimal(value));
        return rule;
    }

    private void loginStudent() {
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "测试学生", "STUDENT", 1L));
    }
}
