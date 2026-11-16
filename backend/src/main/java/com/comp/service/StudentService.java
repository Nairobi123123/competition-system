package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompAwardMapper awardMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final CompCreditRuleMapper creditRulesMapper;
    private final WorkflowService workflowService;

    public Result<Map<String, Object>> stats() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看学生工作台");
        Long userId = UserContext.userId();
        List<CompTeamMember> myRows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, userId)
                        .eq(CompTeamMember::getStatus, "ACCEPTED"));
        List<Long> teamIds = myRows.stream().map(CompTeamMember::getTeamId).collect(Collectors.toList());
        Set<Long> competitionIds = new HashSet<>();
        long inProgress = 0;
        if (!teamIds.isEmpty()) {
            for (CompTeam team : teamMapper.selectBatchIds(teamIds)) {
                CompEdition edition = editionMapper.selectById(team.getEditionId());
                if (edition != null) competitionIds.add(edition.getCompetitionId());
                if ("PENDING_TEACHER".equals(team.getStatus()) || "PENDING_COLLEGE".equals(team.getStatus())
                        || "APPROVED".equals(team.getStatus())) inProgress++;
            }
        }
        long awardCount = teamIds.isEmpty() ? 0 : awardMapper.selectCount(new LambdaQueryWrapper<CompAward>()
                .in(CompAward::getTeamId, teamIds).eq(CompAward::getStatus, "APPROVED"));
        BigDecimal credit = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                        .eq(CompCreditApp::getUserId, userId)
                        .eq(CompCreditApp::getStatus, "APPROVED"))
                .stream().map(CompCreditApp::getApprovedCredit)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> result = new HashMap<>();
        result.put("myContests", competitionIds.size());
        result.put("inProgress", inProgress);
        result.put("awards", awardCount);
        result.put("credit", credit);
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> myAwards() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看我的获奖");
        List<CompTeamMember> myRows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, UserContext.userId())
                        .eq(CompTeamMember::getStatus, "ACCEPTED"));
        List<Long> teamIds = myRows.stream().map(CompTeamMember::getTeamId).collect(Collectors.toList());
        if (teamIds.isEmpty()) return Result.ok(Collections.emptyList());
        List<CompAward> awards = awardMapper.selectList(
                new LambdaQueryWrapper<CompAward>().in(CompAward::getTeamId, teamIds).orderByDesc(CompAward::getId));
        return Result.ok(awards.stream().map(award -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", award.getId());
            row.put("awardLevel", award.getAwardLevel());
            row.put("awardRank", award.getAwardRank());
            row.put("teamId", award.getTeamId());
            row.put("status", award.getStatus());
            row.put("createTime", award.getCreateTime());
            row.put("creditApplied", creditMapper.selectCount(new LambdaQueryWrapper<CompCreditApp>()
                    .eq(CompCreditApp::getAwardId, award.getId())
                    .eq(CompCreditApp::getUserId, UserContext.userId())
                    .ne(CompCreditApp::getStatus, "REJECTED")) > 0);
            CompCreditRule rule = creditRulesMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                    .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()).last("limit 1"));
            row.put("creditValue", rule == null ? null : rule.getCreditValue());
            CompTeam team = teamMapper.selectById(award.getTeamId());
            if (team != null) {
                row.put("teamName", team.getTeamName());
                CompEdition edition = editionMapper.selectById(team.getEditionId());
                if (edition != null) {
                    row.put("editionName", edition.getEditionName());
                    Competition competition = competitionMapper.selectById(edition.getCompetitionId());
                    row.put("compName", competition == null ? "" : competition.getName());
                }
            }
            return row;
        }).collect(Collectors.toList()));
    }

    public Result<List<Map<String, Object>>> myCredits() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看我的学分");
        List<CompCreditApp> apps = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .orderByDesc(CompCreditApp::getId));
        return Result.ok(apps.stream().map(credit -> {
            Map<String, Object> row = new HashMap<>();
            row.put("id", credit.getId());
            row.put("awardId", credit.getAwardId());
            row.put("creditApply", credit.getCreditApply());
            row.put("approvedCredit", credit.getApprovedCredit());
            row.put("status", credit.getStatus());
            row.put("createTime", credit.getCreateTime());
            CompAward award = awardMapper.selectById(credit.getAwardId());
            if (award != null) {
                row.put("award", award.getAwardLevel());
                row.put("awardLevel", award.getAwardLevel());
                row.put("teamId", award.getTeamId());
                CompTeam team = teamMapper.selectById(award.getTeamId());
                if (team != null) {
                    CompEdition edition = editionMapper.selectById(team.getEditionId());
                    if (edition != null) {
                        Competition competition = competitionMapper.selectById(edition.getCompetitionId());
                        row.put("compName", competition == null ? "竞赛信息待补全" : competition.getName());
                    }
                }
            }
            return row;
        }).collect(Collectors.toList()));
    }

    public Result<List<CompCreditRule>> creditRules() {
        if (!UserContext.is("STUDENT", "SCHOOL_ADMIN", "COLLEGE_ADMIN")) return Result.fail("无权查看学分规则");
        return Result.ok(creditRulesMapper.selectList(null));
    }

    public Result<Map<String, Object>> contestDetail(Long id) {
        Competition competition = competitionMapper.selectById(id);
        List<CompEdition> editions = editionMapper.selectList(
                new LambdaQueryWrapper<CompEdition>().eq(CompEdition::getCompetitionId, id));
        Map<String, Object> result = new HashMap<>();
        result.put("contest", competition);
        result.put("editions", editions);
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> myRegistrations() {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以查看报名记录");
        List<CompTeamMember> myRows = memberMapper.selectList(
                new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getUserId, UserContext.userId())
                        .eq(CompTeamMember::getStatus, "ACCEPTED"));
        return Result.ok(myRows.stream().map(member -> {
            CompTeam team = teamMapper.selectById(member.getTeamId());
            Map<String, Object> row = new HashMap<>();
            row.put("teamId", member.getTeamId());
            row.put("roleInTeam", member.getRoleInTeam());
            row.put("status", team == null ? "" : team.getStatus());
            row.put("editionId", team == null ? null : team.getEditionId());
            if (team != null) {
                CompEdition edition = editionMapper.selectById(team.getEditionId());
                row.put("compId", edition == null ? null : edition.getCompetitionId());
            }
            return row;
        }).collect(Collectors.toList()));
    }

    @Transactional
    public Result<?> applyCredit(Map<String, Object> body) {
        if (!UserContext.is("STUDENT")) return Result.fail("仅学生可以申请学分认定");
        Long awardId;
        try {
            awardId = Long.valueOf(body.get("awardId").toString());
        } catch (Exception e) {
            return Result.fail("请选择获奖记录");
        }
        CompAward award = awardMapper.selectById(awardId);
        if (award == null || !"APPROVED".equals(award.getStatus())) return Result.fail("仅已核验获奖可以申请学分");
        long member = memberMapper.selectCount(new LambdaQueryWrapper<CompTeamMember>()
                .eq(CompTeamMember::getTeamId, award.getTeamId())
                .eq(CompTeamMember::getUserId, UserContext.userId())
                .eq(CompTeamMember::getStatus, "ACCEPTED"));
        if (member == 0) return Result.fail("你不属于该获奖队伍");
        CompCreditApp existing = creditMapper.selectOne(new LambdaQueryWrapper<CompCreditApp>()
                .eq(CompCreditApp::getAwardId, awardId)
                .eq(CompCreditApp::getUserId, UserContext.userId())
                .orderByDesc(CompCreditApp::getId)
                .last("limit 1"));
        if (existing != null && !"REJECTED".equals(existing.getStatus())) {
            return Result.fail("该获奖已经提交过学分申请");
        }
        CompCreditRule rule = creditRulesMapper.selectOne(new LambdaQueryWrapper<CompCreditRule>()
                .eq(CompCreditRule::getAwardLevel, award.getAwardLevel()).last("limit 1"));
        if (rule == null) return Result.fail("未配置该获奖等级对应的学分规则");
        BigDecimal approved = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                        .eq(CompCreditApp::getUserId, UserContext.userId())
                        .eq(CompCreditApp::getStatus, "APPROVED"))
                .stream().map(CompCreditApp::getApprovedCredit)
                .filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (approved.add(rule.getCreditValue()).compareTo(new BigDecimal("15")) > 0) {
            return Result.fail("申请后将超过 15 学分认定上限");
        }
        CompCreditApp credit = existing == null ? new CompCreditApp() : existing;
        credit.setAwardId(awardId);
        credit.setTeamId(award.getTeamId());
        credit.setUserId(UserContext.userId());
        credit.setCreditApply(rule.getCreditValue());
        credit.setStatus("PENDING_COLLEGE");
        credit.setApprovedCredit(null);
        credit.setCollegeAuditBy(null);
        credit.setSchoolAuditBy(null);
        credit.setAuditNote(null);
        if (existing == null) creditMapper.insert(credit);
        else creditMapper.updateById(credit);
        workflowService.record("申请学分认定", "CREDIT", credit.getId(), "学生提交学分认定申请");
        return Result.ok(credit);
    }
}
