package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompTeam;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FundServiceTest {

    @Mock
    private CompFundAppMapper fundMapper;
    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompTeamMemberMapper memberMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private WorkflowService workflowService;
    @InjectMocks
    private FundService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void rejectsNonPositiveAmountBeforeDatabaseAccess() {
        loginStudent();
        CompFundApp app = validApplication();
        app.setAmount(BigDecimal.ZERO);

        Result<?> result = service.apply(app);

        assertEquals(400, result.getCode());
        assertEquals("报销金额必须大于 0", result.getMsg());
    }

    @Test
    void teacherCannotApplyForFunds() {
        UserContext.set(new UserContext.LoginUser(
                10L, "t001", "教师", "TEACHER", 1L));

        Result<?> result = service.apply(validApplication());

        assertEquals(400, result.getCode());
        assertEquals("仅学生可以申请经费", result.getMsg());
    }

    @Test
    void rejectsApplicationForTeamStudentDoesNotBelongTo() {
        loginStudent();
        when(teamMapper.selectById(9L)).thenReturn(approvedTeam());
        when(memberMapper.selectCount(any())).thenReturn(0L);

        Result<?> result = service.apply(validApplication());

        assertEquals(400, result.getCode());
        assertEquals("只能为自己所在的队伍申请经费", result.getMsg());
    }

    @Test
    void rejectedFundApplicationIsReusedWithSameInvoice() {
        loginStudent();
        CompFundApp existing = validApplication();
        existing.setId(8L);
        existing.setApplicantId(1L);
        existing.setStatus("REJECTED");
        existing.setTeamName("旧队伍名称");
        existing.setInvoicePath("/uploads/certificates/invoice.pdf");
        existing.setAuditNote("已驳回");
        existing.setBankName("旧银行");
        existing.setBankAccount("6222000000000000");
        when(teamMapper.selectById(9L)).thenReturn(approvedTeam());
        when(memberMapper.selectCount(any())).thenReturn(1L);
        when(fundMapper.selectOne(any())).thenReturn(existing);

        Result<?> result = service.apply(validApplication());

        assertEquals(200, result.getCode());
        assertEquals("PENDING_TEACHER", existing.getStatus());
        assertNull(existing.getAuditNote());
        assertNull(existing.getBankName());
        assertNull(existing.getBankAccount());
        verify(fundMapper).updateById(existing);
        verify(fundMapper, never()).insert(any());
    }

    @Test
    void schoolAdminCanCompleteSimulatedPayment() {
        UserContext.set(new UserContext.LoginUser(
                30L, "s001", "学校管理员", "SCHOOL_ADMIN", null));
        CompFundApp app = validApplication();
        app.setId(8L);
        app.setStatus("APPROVED");
        app.setBankName("中国工商银行");
        app.setBankAccount("6222020202020202");
        when(fundMapper.selectByIdForUpdate(8L)).thenReturn(app);

        Result<?> result = service.markPaid(8L, "测试批次");

        assertEquals(200, result.getCode());
        assertEquals("PAID", app.getStatus());
        assertEquals(30L, app.getPaidBy());
        assertEquals("测试批次", app.getPaymentNote());
        assertTrue(app.getPaidAt() != null);
        verify(fundMapper).updateById(app);
        verify(workflowService).record("经费模拟打款完成", "FUND", 8L,
                "模拟支付 120.00 元；测试批次");
    }

    private CompFundApp validApplication() {
        CompFundApp app = new CompFundApp();
        app.setTeamId(9L);
        app.setFundType("交通费");
        app.setAmount(new BigDecimal("120.00"));
        app.setDescription("市内交通");
        app.setInvoicePath("/uploads/certificates/invoice.pdf");
        return app;
    }

    private CompTeam approvedTeam() {
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setTeacherId(10L);
        team.setCollegeId(1L);
        team.setStatus("APPROVED");
        return team;
    }

    private void loginStudent() {
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "测试学生", "STUDENT", 1L));
    }
}
