package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompTeam;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompWorkMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkServiceTest {

    @Mock
    private CompWorkMapper workMapper;
    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private CompReviewTaskMapper reviewTaskMapper;
    @Mock
    private WorkflowService workflowService;
    @Mock
    private TeamAccessService teamAccessService;
    @InjectMocks
    private WorkService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void rejectedRegistrationCannotUploadWork() throws Exception {
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "学生", "STUDENT", 1L));
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setLeaderId(1L);
        team.setStatus("REJECTED");
        when(teamMapper.selectByIdForUpdate(9L)).thenReturn(team);

        Result<?> result = service.upload(
                new MockMultipartFile("file", "work.pdf", "application/pdf", new byte[]{1}),
                9L,
                "测试作品"
        );

        assertEquals(400, result.getCode());
        assertEquals("报名尚未通过审核，请先完成报名修改和审批", result.getMsg());
    }
}
