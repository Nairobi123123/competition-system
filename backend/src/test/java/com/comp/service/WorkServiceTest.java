package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompEdition;
import com.comp.entity.CompTeam;
import com.comp.entity.CompWork;
import com.comp.entity.CompWorkVersion;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompWorkMapper;
import com.comp.mapper.CompWorkVersionMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkServiceTest {

    @Mock
    private CompWorkMapper workMapper;
    @Mock
    private CompWorkVersionMapper workVersionMapper;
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
    @Mock
    private RuleVersionService ruleVersionService;
    @InjectMocks
    private WorkService service;

    @TempDir
    Path tempDir;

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

    @Test
    void recommendedTeamCannotModifyReviewedWork() throws Exception {
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "学生", "STUDENT", 1L));
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setLeaderId(1L);
        team.setStatus("RECOMMENDED");
        when(teamMapper.selectByIdForUpdate(9L)).thenReturn(team);

        Result<?> result = service.upload(
                new MockMultipartFile("file", "work.pdf", "application/pdf", new byte[]{1}),
                9L,
                "尝试修改已推荐作品"
        );

        assertEquals(400, result.getCode());
        assertEquals("作品已完成评审和校级推荐，不能再修改", result.getMsg());
    }

    @Test
    void uploadCreatesCurrentVersionRecord() throws Exception {
        ReflectionTestUtils.setField(service, "uploadDir", tempDir.toString());
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "学生", "STUDENT", 1L));
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setLeaderId(1L);
        team.setEditionId(2L);
        team.setTeacherId(10L);
        team.setStatus("APPROVED");
        CompEdition edition = new CompEdition();
        edition.setId(2L);
        when(teamMapper.selectByIdForUpdate(9L)).thenReturn(team);
        when(reviewTaskMapper.selectCount(any())).thenReturn(0L);
        when(ruleVersionService.teamRule(2L, null)).thenReturn(rule());
        when(workMapper.selectOne(any())).thenReturn(null);
        when(workVersionMapper.selectList(any())).thenReturn(List.of());

        Result<?> result = service.upload(
                new MockMultipartFile("file", "work.pdf", "application/pdf", new byte[]{1, 2, 3}),
                9L,
                "版本测试作品"
        );

        assertEquals(200, result.getCode());
        ArgumentCaptor<CompWorkVersion> captor = ArgumentCaptor.forClass(CompWorkVersion.class);
        verify(workVersionMapper).insert(captor.capture());
        assertEquals(1, captor.getValue().getVersionNo());
        assertEquals("CURRENT", captor.getValue().getStatus());
        assertEquals(1L, captor.getValue().getSubmittedBy());
        assertEquals("版本测试作品", captor.getValue().getWorkTitle());
        verify(workMapper).insert(any());
    }

    @Test
    void secondUploadArchivesPreviousVersion() throws Exception {
        ReflectionTestUtils.setField(service, "uploadDir", tempDir.toString());
        UserContext.set(new UserContext.LoginUser(1L, "2023001", "学生", "STUDENT", 1L));
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setLeaderId(1L);
        team.setEditionId(2L);
        team.setStatus("APPROVED");
        CompEdition edition = new CompEdition();
        CompWork work = new CompWork();
        work.setId(3L);
        work.setTeamId(9L);
        work.setVersion(1);
        CompWorkVersion current = new CompWorkVersion();
        current.setId(5L);
        current.setTeamId(9L);
        current.setVersionNo(1);
        current.setStatus("CURRENT");
        when(teamMapper.selectByIdForUpdate(9L)).thenReturn(team);
        when(reviewTaskMapper.selectCount(any())).thenReturn(0L);
        when(ruleVersionService.teamRule(2L, null)).thenReturn(rule());
        when(workMapper.selectOne(any())).thenReturn(work);
        when(workVersionMapper.selectList(any())).thenReturn(List.of(current));

        Result<?> result = service.upload(
                new MockMultipartFile("file", "work-v2.pdf", "application/pdf", new byte[]{4, 5}),
                9L,
                "第二版作品"
        );

        assertEquals(200, result.getCode());
        assertEquals("HISTORY", current.getStatus());
        verify(workVersionMapper).updateById(current);
        ArgumentCaptor<CompWorkVersion> captor = ArgumentCaptor.forClass(CompWorkVersion.class);
        verify(workVersionMapper).insert(captor.capture());
        assertEquals(2, captor.getValue().getVersionNo());
        assertEquals("CURRENT", captor.getValue().getStatus());
        verify(workMapper).updateById(work);
    }

    private RuleVersionService.RuleSnapshot rule() {
        return new RuleVersionService.RuleSnapshot(
                1L, 1, false, 0, 1, 1, 3, 1, LocalDateTime.now().plusDays(1),
                java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), java.util.Map.of()
        );
    }
}
