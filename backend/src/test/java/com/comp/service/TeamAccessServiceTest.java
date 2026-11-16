package com.comp.service;

import com.comp.common.UserContext;
import com.comp.entity.CompTeam;
import com.comp.entity.CompUser;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamAccessServiceTest {

    @Mock
    private CompTeamMapper teamMapper;
    @Mock
    private CompTeamMemberMapper memberMapper;
    @Mock
    private CompReviewTaskMapper reviewTaskMapper;
    @Mock
    private CompUserMapper userMapper;
    @InjectMocks
    private TeamAccessService service;

    @AfterEach
    void clearContext() {
        UserContext.clear();
    }

    @Test
    void studentCanOnlyViewOwnTeam() {
        CompTeam team = team(10L, 1L, 20L);
        login(1L, "STUDENT", 1L);

        when(memberMapper.selectCount(any())).thenReturn(1L, 0L);

        assertTrue(service.canView(team));
        assertFalse(service.canView(team));
    }

    @Test
    void collegeAdminCanOnlyViewOwnCollege() {
        CompTeam ownCollege = team(10L, 1L, 20L);
        CompTeam otherCollege = team(11L, 2L, 21L);
        login(30L, "COLLEGE_ADMIN", 1L);

        CompUser admin = new CompUser();
        admin.setId(30L);
        admin.setCollegeId(1L);
        when(userMapper.selectById(30L)).thenReturn(admin);

        assertTrue(service.canView(ownCollege));
        assertFalse(service.canView(otherCollege));
    }

    private CompTeam team(Long id, Long collegeId, Long teacherId) {
        CompTeam team = new CompTeam();
        team.setId(id);
        team.setCollegeId(collegeId);
        team.setTeacherId(teacherId);
        return team;
    }

    private void login(Long id, String type, Long collegeId) {
        UserContext.set(new UserContext.LoginUser(id, "user" + id, "测试用户", type, collegeId));
    }
}
