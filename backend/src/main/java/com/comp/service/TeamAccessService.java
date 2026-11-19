package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.UserContext;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TeamAccessService {

    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompReviewTaskMapper reviewTaskMapper;
    private final CompUserMapper userMapper;

    public boolean canView(Long teamId) {
        return teamId != null && canView(teamMapper.selectById(teamId));
    }

    public boolean canView(CompTeam team) {
        Long userId = UserContext.userId();
        if (team == null || userId == null) return false;

        if (UserContext.is("SCHOOL_ADMIN")) return true;
        if (UserContext.is("COLLEGE_ADMIN")) {
            CompUser admin = userMapper.selectById(userId);
            return admin != null && admin.getCollegeId() != null
                    && Objects.equals(admin.getCollegeId(), team.getCollegeId());
        }
        if (UserContext.is("STUDENT")) {
            return memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                    .eq(CompTeamMember::getTeamId, team.getId())
                    .eq(CompTeamMember::getUserId, userId)
                    .eq(CompTeamMember::getStatus, ACCEPTED)) > 0;
        }
        if (UserContext.is("TEACHER")) {
            return Objects.equals(team.getTeacherId(), userId);
        }
        if (UserContext.is("EXPERT")) {
            return reviewTaskMapper.selectCount(new LambdaQueryWrapper<CompReviewTask>()
                    .eq(CompReviewTask::getTeamId, team.getId())
                    .eq(CompReviewTask::getExpertId, userId)
                    .in(CompReviewTask::getStatus, PENDING, COMPLETED)) > 0;
        }
        return false;
    }

    public boolean canAccessWork(Long teamId) {
        CompTeam team = teamMapper.selectById(teamId);
        return team != null && canAccessWork(team);
    }

    public boolean canAccessWork(CompTeam team) {
        if (team == null) return false;
        if (UserContext.is("STUDENT")) {
            Long userId = UserContext.userId();
            return userId != null && memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                    .eq(CompTeamMember::getTeamId, team.getId())
                    .eq(CompTeamMember::getUserId, userId)
                    .eq(CompTeamMember::getStatus, ACCEPTED)) > 0;
        }
        return canView(team);
    }

    public boolean canAccessFund(CompFundApp app, CompTeam team) {
        Long userId = UserContext.userId();
        if (app == null || team == null || userId == null) return false;
        if (Objects.equals(app.getApplicantId(), userId) || UserContext.is("SCHOOL_ADMIN")) return true;
        if (UserContext.is("TEACHER") && Objects.equals(team.getTeacherId(), userId)) return true;
        if (UserContext.is("COLLEGE_ADMIN")) {
            CompUser admin = userMapper.selectById(userId);
            return admin != null && admin.getCollegeId() != null
                    && Objects.equals(admin.getCollegeId(), team.getCollegeId());
        }
        return false;
    }
}
