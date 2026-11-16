package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final CompTeamMapper teamMapper;
    private final CompAwardMapper awardMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final CompUserMapper userMapper;
    private final CompCollegeMapper collegeMapper;

    public Result<Map<String, Object>> collegeStats() {
        if (!UserContext.is("COLLEGE_ADMIN")) return Result.fail("仅学院管理员可以查看本院统计");
        CompUser admin = userMapper.selectById(UserContext.userId());
        Long collegeId = admin == null ? null : admin.getCollegeId();
        List<CompTeam> collegeTeams = teamMapper.selectList(
                new LambdaQueryWrapper<CompTeam>().eq(CompTeam::getCollegeId, collegeId));
        long pending = teamMapper.selectCount(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getCollegeId, collegeId).eq(CompTeam::getStatus, "PENDING_COLLEGE"));
        List<Long> teamIds = collegeTeams.stream().map(CompTeam::getId).collect(Collectors.toList());
        long awards = teamIds.isEmpty() ? 0 : awardMapper.selectCount(new LambdaQueryWrapper<CompAward>()
                .in(CompAward::getTeamId, teamIds).eq(CompAward::getStatus, "APPROVED"));
        Map<String, Long> distribution = new LinkedHashMap<>();
        for (CompTeam team : collegeTeams) {
            CompEdition edition = editionMapper.selectById(team.getEditionId());
            if (edition == null) continue;
            Competition competition = competitionMapper.selectById(edition.getCompetitionId());
            distribution.merge(competition == null ? "未知" : competition.getName(), 1L, Long::sum);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("total", collegeTeams.size());
        result.put("pendingCollege", pending);
        result.put("awards", awards);
        result.put("distribution", distribution);
        return Result.ok(result);
    }

    public Result<Map<String, Object>> schoolStats() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看全校统计");
        long totalTeams = teamMapper.selectCount(null);
        long pendingSchool = teamMapper.selectCount(
                new LambdaQueryWrapper<CompTeam>().eq(CompTeam::getStatus, "APPROVED"));
        long recommendedTeams = teamMapper.selectCount(
                new LambdaQueryWrapper<CompTeam>().eq(CompTeam::getStatus, "RECOMMENDED"));
        long approvedAwards = awardMapper.selectCount(
                new LambdaQueryWrapper<CompAward>().eq(CompAward::getStatus, "APPROVED"));
        long totalCredits = creditMapper.selectCount(null);
        BigDecimal approvedCredits = creditMapper.selectList(
                        new LambdaQueryWrapper<CompCreditApp>().eq(CompCreditApp::getStatus, "APPROVED"))
                .stream().map(CompCreditApp::getApprovedCredit)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Long> collegeDistribution = new LinkedHashMap<>();
        for (CompCollege college : collegeMapper.selectList(null)) {
            collegeDistribution.put(college.getName(), teamMapper.selectCount(
                    new LambdaQueryWrapper<CompTeam>().eq(CompTeam::getCollegeId, college.getId())));
        }
        Map<String, Long> awardDistribution = new LinkedHashMap<>();
        for (CompAward award : awardMapper.selectList(
                new LambdaQueryWrapper<CompAward>().eq(CompAward::getStatus, "APPROVED"))) {
            awardDistribution.merge(award.getAwardLevel() == null ? "未分级" : award.getAwardLevel(), 1L, Long::sum);
        }
        Map<String, Object> result = new HashMap<>();
        result.put("totalTeams", totalTeams);
        result.put("approvedTeams", recommendedTeams);
        result.put("pendingSchool", pendingSchool);
        result.put("awards", approvedAwards);
        result.put("credits", totalCredits);
        result.put("approvedCredits", approvedCredits);
        result.put("collegeDist", collegeDistribution);
        result.put("awardDist", awardDistribution);
        return Result.ok(result);
    }
}
