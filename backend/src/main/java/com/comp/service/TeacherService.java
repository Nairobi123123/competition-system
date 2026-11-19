package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TeacherService {

    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompWorkMapper workMapper;
    private final CompWorkVersionMapper workVersionMapper;
    private final CompAwardMapper awardMapper;
    private final CompFundAppMapper fundMapper;
    private final CompUserMapper userMapper;

    public Result<Map<String, Object>> stats() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看教师工作台");
        Long teacherId = UserContext.userId();
        long pending = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, teacherId).eq(CompTeam::getStatus, PENDING_TEACHER));
        long totalTeams = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, teacherId).eq(CompTeam::getTeacherConfirm, 1));
        long returned = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, teacherId)
                .eq(CompTeam::getStatus, REJECTED));
        List<CompTeam> myTeams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, teacherId)
                .eq(CompTeam::getTeacherConfirm, 1)
                .ne(CompTeam::getStatus, CANCELED));

        List<Long> myTeamIds = myTeams.stream().map(CompTeam::getId).toList();
        long works = myTeamIds.isEmpty() ? 0 : workMapper.selectCount(
                new LambdaQueryWrapper<CompWork>().in(CompWork::getTeamId, myTeamIds));
        long awards = awardMapper.selectCount(new LambdaQueryWrapper<CompAward>()
                .eq(CompAward::getStatus, APPROVED)
                .inSql(CompAward::getTeamId,
                        "SELECT id FROM comp_team WHERE teacher_id = " + teacherId));
        long pendingFund = fundMapper.selectCount(new LambdaQueryWrapper<CompFundApp>()
                .eq(CompFundApp::getStatus, PENDING_TEACHER)
                .inSql(CompFundApp::getTeamId,
                        "SELECT id FROM comp_team WHERE teacher_id = " + teacherId));
        Map<String, Object> result = new HashMap<>();
        result.put("pending", pending);
        result.put("totalTeams", totalTeams);
        result.put("returned", returned);
        result.put("works", works);
        result.put("awards", awards);
        result.put("pendingFund", pendingFund);
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> myTeams() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看指导队伍");
        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, UserContext.userId())
                .ne(CompTeam::getStatus, CANCELED)
                .and(w -> w.eq(CompTeam::getStatus, PENDING_TEACHER)
                        .or().eq(CompTeam::getTeacherConfirm, 1))
                .orderByDesc(CompTeam::getId));
        return Result.ok(teams.stream().map(team -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("status", team.getStatus());
            row.put("createTime", team.getCreateTime());
            List<CompTeamMember> members = memberMapper.selectList(
                    new LambdaQueryWrapper<CompTeamMember>().eq(CompTeamMember::getTeamId, team.getId()));
            row.put("memberCount", members.size());
            row.put("members", members.stream().map(member -> {
                CompUser user = userMapper.selectById(member.getUserId());
                Map<String, Object> memberRow = new HashMap<>();
                memberRow.put("realName", user == null ? "" : user.getRealName());
                memberRow.put("username", user == null ? "" : user.getUsername());
                memberRow.put("roleInTeam", member.getRoleInTeam());
                return memberRow;
            }).collect(Collectors.toList()));
            return row;
        }).collect(Collectors.toList()));
    }

    public Result<List<Map<String, Object>>> works() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看作品进度");

        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                        .eq(CompTeam::getTeacherId, UserContext.userId())
                        .eq(CompTeam::getTeacherConfirm, 1)
                        .ne(CompTeam::getStatus, CANCELED)
                        .orderByDesc(CompTeam::getId)
        );
        if (teams.isEmpty()) return Result.ok(List.of());
        List<Long> teamIds = teams.stream().map(CompTeam::getId).toList();
        Map<Long, CompWork> works = workMapper.selectList(new LambdaQueryWrapper<CompWork>()
                        .in(CompWork::getTeamId, teamIds))
                .stream().collect(Collectors.toMap(CompWork::getTeamId, item -> item, (left, right) -> left));
        Map<Long, Long> versionCounts = workVersionMapper.selectList(
                        new LambdaQueryWrapper<CompWorkVersion>()
                                .in(CompWorkVersion::getTeamId, teamIds)
                                .ne(CompWorkVersion::getStatus, VOIDED))
                .stream().collect(Collectors.groupingBy(
                        CompWorkVersion::getTeamId, Collectors.counting()));

        return Result.ok(teams.stream().map(team -> {
            Map<String, Object> row = new HashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("teamStatus", team.getStatus());
            row.put("rejectReason", team.getRejectReason());
            CompWork work = works.get(team.getId());
            row.put("workTitle", work == null ? null : work.getWorkTitle());
            row.put("submitTime", work == null ? null : work.getSubmitTime());
            row.put("version", work == null ? null : work.getVersion());
            row.put("hasFile", work != null && work.getFilePath() != null);
            row.put("versionCount", versionCounts.getOrDefault(team.getId(), 0L));
            return row;
        }).collect(Collectors.toList()));
    }

    public Result<List<Map<String, Object>>> achievements() {
        if (!UserContext.is("TEACHER")) return Result.fail("仅指导教师可以查看指导成果");
        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getTeacherId, UserContext.userId())
                .ne(CompTeam::getStatus, CANCELED)
                .and(w -> w.eq(CompTeam::getStatus, PENDING_TEACHER)
                        .or().eq(CompTeam::getTeacherConfirm, 1)));
        List<Long> teamIds = teams.stream().map(CompTeam::getId).collect(Collectors.toList());
        if (teamIds.isEmpty()) return Result.ok(Collections.emptyList());
        List<CompAward> awards = awardMapper.selectList(
                new LambdaQueryWrapper<CompAward>().in(CompAward::getTeamId, teamIds));
        Map<Long, String> teamNames = teams.stream()
                .collect(Collectors.toMap(CompTeam::getId, CompTeam::getTeamName));
        return Result.ok(awards.stream().map(award -> {
            Map<String, Object> row = new HashMap<>();
            row.put("awardLevel", award.getAwardLevel());
            row.put("awardRank", award.getAwardRank());
            row.put("teamName", teamNames.get(award.getTeamId()));
            row.put("status", award.getStatus());
            row.put("createTime", award.getCreateTime());
            return row;
        }).collect(Collectors.toList()));
    }
}
