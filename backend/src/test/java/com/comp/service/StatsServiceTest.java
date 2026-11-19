package com.comp.service;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompWork;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompWorkMapper;
import com.comp.mapper.CompetitionMapper;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class StatsServiceTest {

    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompAwardMapper awardMapper;
    @Mock
    private CompCreditAppMapper creditMapper;
    @Mock
    private CompEditionMapper editionMapper;
    @Mock
    private CompetitionMapper competitionMapper;
    @Mock
    private CompUserMapper userMapper;
    @Mock
    private CompCollegeMapper collegeMapper;
    @Mock
    private CompWorkMapper workMapper;
    @Mock
    private CompReviewTaskMapper reviewTaskMapper;
    @Mock
    private CompFundAppMapper fundMapper;
    @Mock
    private RuleVersionService ruleVersionService;
    @InjectMocks
    private StatsService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void schoolStatsBatchesWorksAndReviews() {
        UserContext.set(new UserContext.LoginUser(
                30L, "s001", "学校管理员", "SCHOOL_ADMIN", null));
        CompTeam team = new CompTeam();
        team.setId(9L);
        team.setEditionId(2L);
        team.setRuleVersionId(3L);
        team.setStatus("APPROVED");
        when(teamMapper.selectList(any())).thenReturn(List.of(team), List.of(team));
        CompWork work = new CompWork();
        work.setTeamId(9L);
        work.setFilePath("works/test.pdf");
        when(workMapper.selectList(any())).thenReturn(List.of(work));
        CompReviewTask completed = new CompReviewTask();
        completed.setTeamId(9L);
        completed.setStatus("COMPLETED");
        when(reviewTaskMapper.selectList(any())).thenReturn(List.of(completed));
        when(ruleVersionService.teamReviewExpertCounts(any())).thenReturn(Map.of(9L, 1));
        when(teamMapper.selectCount(any())).thenReturn(0L);
        when(awardMapper.selectCount(any())).thenReturn(0L);
        when(creditMapper.selectCount(any())).thenReturn(0L);
        when(fundMapper.selectCount(any())).thenReturn(0L);
        when(creditMapper.selectList(any())).thenReturn(List.of());
        when(awardMapper.selectList(any())).thenReturn(List.of());
        when(collegeMapper.selectList(any())).thenReturn(List.of());

        Result<Map<String, Object>> result = service.schoolStats();

        assertEquals(200, result.getCode());
        assertEquals(1L, result.getData().get("pendingSchool"));
        verify(ruleVersionService).teamReviewExpertCounts(any());
        verify(workMapper, never()).selectOne(any());
        verify(reviewTaskMapper, never()).selectCount(any());
    }
}
