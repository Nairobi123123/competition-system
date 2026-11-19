package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.CsvUtils;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompAward;
import com.comp.entity.CompCollege;
import com.comp.entity.CompCreditApp;
import com.comp.entity.CompEdition;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.entity.Competition;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCollegeMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompetitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportExportService {

    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompUserMapper userMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final CompCollegeMapper collegeMapper;
    private final CompReviewTaskMapper reviewMapper;
    private final CompAwardMapper awardMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompFundAppMapper fundMapper;
    private final RuleVersionService ruleVersionService;
    private final WorkflowService workflowService;

    public Result<ExportFile> export(String type, Long editionId, Long collegeId,
                                     String major, String grade, String status) {
        if (!UserContext.is("SCHOOL_ADMIN", "COLLEGE_ADMIN")) {
            return Result.fail("仅学校或学院管理员可以导出报表");
        }
        Long effectiveCollegeId = collegeId;
        if (UserContext.is("COLLEGE_ADMIN")) {
            CompUser admin = userMapper.selectById(UserContext.userId());
            if (admin == null || admin.getCollegeId() == null) {
                return Result.fail("学院管理员未绑定学院");
            }
            if (collegeId != null && !Objects.equals(collegeId, admin.getCollegeId())) {
                return Result.fail("学院管理员只能导出本院数据");
            }
            effectiveCollegeId = admin.getCollegeId();
        }
        String normalizedType = type == null ? "" : type.trim().toLowerCase();
        ExportFile file = switch (normalizedType) {
            case "registrations" -> registrations(editionId, effectiveCollegeId, major, grade, status);
            case "quotas" -> quotas(editionId, effectiveCollegeId);
            case "reviews" -> reviews(editionId, effectiveCollegeId, major, grade, status);
            case "awards" -> awards(editionId, effectiveCollegeId, status);
            case "credits" -> credits(editionId, effectiveCollegeId, status);
            case "funds" -> funds(editionId, effectiveCollegeId, status);
            default -> null;
        };
        if (file == null) return Result.fail("不支持的报表类型");
        workflowService.record("导出业务报表", "REPORT", null,
                normalizedType + "；记录数=" + file.rowCount()
                        + "；editionId=" + editionId
                        + "；collegeId=" + effectiveCollegeId
                        + "；major=" + major
                        + "；grade=" + grade
                        + "；status=" + status);
        return Result.ok(file);
    }

    private ExportFile registrations(Long editionId, Long collegeId, String major,
                                     String grade, String status) {
        List<CompTeam> teams = filteredTeams(editionId, collegeId, major, grade, status);
        ExportContext context = context(teams);
        List<List<?>> rows = new ArrayList<>();
        for (CompTeam team : teams) {
            List<CompTeamMember> members = context.membersByTeam.getOrDefault(team.getId(), List.of());
            String memberText = members.stream()
                    .sorted(Comparator.comparing(CompTeamMember::getMemberRank,
                            Comparator.nullsLast(Long::compareTo)))
                    .map(member -> {
                        CompUser user = context.users.get(member.getUserId());
                        return member.getMemberRank() + "." + (user == null ? "" : user.getRealName())
                                + "(" + (user == null ? "" : user.getUsername()) + ")";
                    }).collect(Collectors.joining("；"));
            CompUser leader = context.users.get(team.getLeaderId());
            CompUser teacher = context.users.get(team.getTeacherId());
            CompCollege college = context.colleges.get(team.getCollegeId());
            rows.add(row(
                    context.competitionName(team.getEditionId()),
                    context.editionName(team.getEditionId()),
                    team.getTeamName(),
                    team.getStatus(),
                    college == null ? "" : college.getName(),
                    leader == null ? "" : leader.getRealName(),
                    leader == null ? "" : leader.getUsername(),
                    leader == null ? "" : leader.getMajor(),
                    leader == null ? "" : leader.getGrade(),
                    memberText,
                    teacher == null ? "" : teacher.getRealName(),
                    team.getCreateTime()
            ));
        }
        return file("报名名单", "报名名单", List.of(
                "竞赛", "届次", "队伍", "状态", "学院", "队长", "学号", "专业", "年级",
                "成员排名", "指导教师", "创建时间"
        ), rows);
    }

    private ExportFile quotas(Long editionId, Long collegeId) {
        List<CompEdition> editions = editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                .eq(editionId != null, CompEdition::getId, editionId)
                .orderByAsc(CompEdition::getId));
        List<CompCollege> colleges = collegeMapper.selectList(new LambdaQueryWrapper<CompCollege>()
                .eq(collegeId != null, CompCollege::getId, collegeId)
                .orderByAsc(CompCollege::getId));
        List<CompTeam> approvedTeams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .in(CompTeam::getStatus, APPROVED, RECOMMENDED)
                .eq(editionId != null, CompTeam::getEditionId, editionId)
                .eq(collegeId != null, CompTeam::getCollegeId, collegeId));
        Map<String, Long> used = approvedTeams.stream().collect(Collectors.groupingBy(
                team -> team.getEditionId() + ":" + team.getCollegeId(), Collectors.counting()));
        List<List<?>> rows = new ArrayList<>();
        for (CompEdition edition : editions) {
            RuleVersionService.RuleSnapshot rule = ruleVersionService.currentRule(edition.getId());
            Competition competition = competitionMapper.selectById(edition.getCompetitionId());
            for (CompCollege college : colleges) {
                Integer quota = rule.quotas().get(college.getId());
                if (quota == null) continue;
                long usedCount = used.getOrDefault(edition.getId() + ":" + college.getId(), 0L);
                rows.add(row(competition == null ? "" : competition.getName(),
                        edition.getEditionName(), college.getName(), quota, usedCount,
                        Math.max(0, quota - usedCount)));
            }
        }
        return file("学院名额使用表", "学院名额使用表",
                List.of("竞赛", "届次", "学院", "名额", "已用", "剩余"), rows);
    }

    private ExportFile reviews(Long editionId, Long collegeId, String major,
                               String grade, String status) {
        List<CompTeam> teams = filteredTeams(editionId, collegeId, major, grade, status);
        if (teams.isEmpty()) return file("专家评分汇总", "专家评分汇总",
                reviewHeaders(), List.of());
        ExportContext context = context(teams);
        List<Long> teamIds = teams.stream().map(CompTeam::getId).toList();
        List<CompReviewTask> tasks = reviewMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .in(CompReviewTask::getTeamId, teamIds)
                .ne(CompReviewTask::getStatus, VOIDED)
                .orderByAsc(CompReviewTask::getTeamId)
                .orderByAsc(CompReviewTask::getId));
        Map<Long, List<CompReviewTask>> byTeam = tasks.stream()
                .collect(Collectors.groupingBy(CompReviewTask::getTeamId, LinkedHashMap::new, Collectors.toList()));
        List<List<?>> rows = new ArrayList<>();
        for (CompTeam team : teams) {
            List<CompReviewTask> teamTasks = byTeam.getOrDefault(team.getId(), List.of());
            List<CompReviewTask> completed = teamTasks.stream()
                    .filter(task -> COMPLETED.equals(task.getStatus()) && task.getScore() != null)
                    .toList();
            BigDecimal average = completed.isEmpty() ? null : completed.stream()
                    .map(CompReviewTask::getScore).reduce(BigDecimal.ZERO, BigDecimal::add)
                    .divide(BigDecimal.valueOf(completed.size()), 2, RoundingMode.HALF_UP);
            BigDecimal minimum = completed.stream().map(CompReviewTask::getScore)
                    .min(BigDecimal::compareTo).orElse(null);
            BigDecimal maximum = completed.stream().map(CompReviewTask::getScore)
                    .max(BigDecimal::compareTo).orElse(null);
            String details = completed.stream().map(task -> {
                CompUser expert = context.users.get(task.getExpertId());
                return (expert == null ? "专家" : expert.getRealName()) + ":" + task.getScore()
                        + "分/" + (task.getComment() == null ? "" : task.getComment());
            }).collect(Collectors.joining("；"));
            rows.add(row(
                    context.competitionName(team.getEditionId()),
                    context.editionName(team.getEditionId()),
                    team.getTeamName(),
                    teamTasks.size(),
                    completed.size(),
                    average,
                    minimum,
                    maximum,
                    details,
                    team.getStatus()
            ));
        }
        return file("专家评分汇总", "专家评分汇总", reviewHeaders(), rows);
    }

    private ExportFile awards(Long editionId, Long collegeId, String status) {
        List<CompAward> awards = awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                .eq(editionId != null, CompAward::getEditionId, editionId)
                .eq(status != null && !status.isBlank(), CompAward::getStatus, status)
                .orderByDesc(CompAward::getId));
        Set<Long> teamIds = awards.stream().map(CompAward::getTeamId).collect(Collectors.toSet());
        Map<Long, CompTeam> teams = teamIds.isEmpty() ? Map.of()
                : teamMapper.selectBatchIds(teamIds).stream()
                .filter(team -> collegeId == null || Objects.equals(team.getCollegeId(), collegeId))
                .collect(Collectors.toMap(CompTeam::getId, Function.identity()));
        ExportContext context = context(new ArrayList<>(teams.values()));
        List<List<?>> rows = new ArrayList<>();
        for (CompAward award : awards) {
            CompTeam team = teams.get(award.getTeamId());
            if (team == null) continue;
            CompCollege college = context.colleges.get(team.getCollegeId());
            CompUser leader = context.users.get(team.getLeaderId());
            rows.add(row(
                    context.competitionName(team.getEditionId()),
                    context.editionName(team.getEditionId()),
                    team.getTeamName(),
                    college == null ? "" : college.getName(),
                    leader == null ? "" : leader.getRealName(),
                    award.getAwardLevel(),
                    award.getAwardRank(),
                    award.getStatus(),
                    award.getAuditNote(),
                    award.getCreateTime()
            ));
        }
        return file("获奖名单", "获奖名单", List.of(
                "竞赛", "届次", "队伍", "学院", "队长", "获奖级别", "获奖等级",
                "核验状态", "审核意见", "登记时间"
        ), rows);
    }

    private ExportFile credits(Long editionId, Long collegeId, String status) {
        List<CompCreditApp> credits = creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .eq(status != null && !status.isBlank(), CompCreditApp::getStatus, status)
                .orderByDesc(CompCreditApp::getId));
        Set<Long> userIds = credits.stream().map(CompCreditApp::getUserId).collect(Collectors.toSet());
        Map<Long, CompUser> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .filter(user -> collegeId == null || Objects.equals(user.getCollegeId(), collegeId))
                .collect(Collectors.toMap(CompUser::getId, Function.identity()));
        Set<Long> teamIds = credits.stream().map(CompCreditApp::getTeamId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CompTeam> teams = teamIds.isEmpty() ? Map.of()
                : teamMapper.selectBatchIds(teamIds).stream()
                .filter(team -> editionId == null || Objects.equals(team.getEditionId(), editionId))
                .collect(Collectors.toMap(CompTeam::getId, Function.identity()));
        Set<Long> awardIds = credits.stream().map(CompCreditApp::getAwardId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, CompAward> awards = awardIds.isEmpty() ? Map.of()
                : awardMapper.selectBatchIds(awardIds).stream()
                .collect(Collectors.toMap(CompAward::getId, Function.identity()));
        ExportContext context = context(new ArrayList<>(teams.values()));
        List<List<?>> rows = new ArrayList<>();
        for (CompCreditApp credit : credits) {
            CompUser user = users.get(credit.getUserId());
            if (user == null) continue;
            CompTeam team = teams.get(credit.getTeamId());
            if (team == null && editionId != null) continue;
            CompAward award = awards.get(credit.getAwardId());
            CompCollege college = context.colleges.get(user.getCollegeId());
            String awardLevel = award == null
                    ? credit.getExternalAwardLevel() : award.getAwardLevel();
            String competitionName = team == null
                    ? defaultString(credit.getExternalCompetition())
                    : context.competitionName(team.getEditionId());
            String editionName = team == null ? "" : context.editionName(team.getEditionId());
            rows.add(row(
                    user.getRealName(),
                    user.getUsername(),
                    college == null ? "" : college.getName(),
                    competitionName,
                    editionName,
                    defaultString(awardLevel),
                    credit.getCreditApply(),
                    credit.getApprovedCredit(),
                    credit.getStatus(),
                    credit.getAuditNote(),
                    credit.getCreateTime()
            ));
        }
        return file("学分认定汇总", "学分认定汇总", List.of(
                "学生", "学号", "学院", "竞赛", "届次", "获奖等级",
                "申请学分", "最终学分", "状态", "审核意见", "申请时间"
        ), rows);
    }

    private String defaultString(String value) {
        return value == null ? "" : value;
    }

    private ExportFile funds(Long editionId, Long collegeId, String status) {
        List<CompFundApp> funds = fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .eq(status != null && !status.isBlank(), CompFundApp::getStatus, status)
                .orderByDesc(CompFundApp::getId));
        Set<Long> teamIds = funds.stream().map(CompFundApp::getTeamId).collect(Collectors.toSet());
        Map<Long, CompTeam> teams = teamIds.isEmpty() ? Map.of()
                : teamMapper.selectBatchIds(teamIds).stream()
                .filter(team -> editionId == null || Objects.equals(team.getEditionId(), editionId))
                .filter(team -> collegeId == null || Objects.equals(team.getCollegeId(), collegeId))
                .collect(Collectors.toMap(CompTeam::getId, Function.identity()));
        ExportContext context = context(new ArrayList<>(teams.values()));
        boolean schoolAdmin = UserContext.is("SCHOOL_ADMIN");
        List<List<?>> rows = new ArrayList<>();
        for (CompFundApp fund : funds) {
            CompTeam team = teams.get(fund.getTeamId());
            if (team == null) continue;
            CompUser applicant = context.users.get(fund.getApplicantId());
            rows.add(row(
                    context.competitionName(team.getEditionId()),
                    context.editionName(team.getEditionId()),
                    team.getTeamName(),
                    applicant == null ? "" : applicant.getRealName(),
                    fund.getFundType(),
                    fund.getAmount(),
                    fund.getDescription(),
                    fund.getStatus(),
                    schoolAdmin ? fund.getBankName() : "",
                    schoolAdmin ? fund.getBankAccount() : "",
                    fund.getAuditNote(),
                    fund.getCreateTime()
            ));
        }
        return file("经费报销汇总", "经费报销汇总", List.of(
                "竞赛", "届次", "队伍", "申请人", "费用类型", "金额", "说明",
                "状态", "开户行", "银行卡号", "审核意见", "申请时间"
        ), rows);
    }

    private List<CompTeam> filteredTeams(Long editionId, Long collegeId, String major,
                                         String grade, String status) {
        List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(editionId != null, CompTeam::getEditionId, editionId)
                .eq(collegeId != null, CompTeam::getCollegeId, collegeId)
                .eq(status != null && !status.isBlank(), CompTeam::getStatus, status)
                .orderByDesc(CompTeam::getId));
        if ((major == null || major.isBlank()) && (grade == null || grade.isBlank())) return teams;
        if (teams.isEmpty()) return teams;
        List<Long> teamIds = teams.stream().map(CompTeam::getId).toList();
        List<CompTeamMember> members = memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                .in(CompTeamMember::getTeamId, teamIds)
                .eq(CompTeamMember::getStatus, ACCEPTED));
        Set<Long> userIds = members.stream().map(CompTeamMember::getUserId).collect(Collectors.toSet());
        Map<Long, CompUser> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(CompUser::getId, Function.identity()));
        Set<Long> matchedTeams = new HashSet<>();
        for (CompTeamMember member : members) {
            CompUser user = users.get(member.getUserId());
            if (user == null) continue;
            if (major != null && !major.isBlank() && !Objects.equals(user.getMajor(), major)) continue;
            if (grade != null && !grade.isBlank() && !Objects.equals(user.getGrade(), grade)) continue;
            matchedTeams.add(member.getTeamId());
        }
        return teams.stream().filter(team -> matchedTeams.contains(team.getId())).toList();
    }

    private ExportContext context(List<CompTeam> teams) {
        Set<Long> editionIds = teams.stream().map(CompTeam::getEditionId).collect(Collectors.toSet());
        List<CompEdition> editions = editionIds.isEmpty() ? List.of()
                : editionMapper.selectBatchIds(editionIds);
        Map<Long, CompEdition> editionMap = editions.stream()
                .collect(Collectors.toMap(CompEdition::getId, Function.identity()));
        Set<Long> competitionIds = editions.stream().map(CompEdition::getCompetitionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Competition> competitions = competitionIds.isEmpty() ? Map.of()
                : competitionMapper.selectBatchIds(competitionIds).stream()
                .collect(Collectors.toMap(Competition::getId, Function.identity()));
        Set<Long> userSet = new HashSet<>();
        teams.forEach(team -> {
            if (team.getLeaderId() != null) userSet.add(team.getLeaderId());
            if (team.getTeacherId() != null) userSet.add(team.getTeacherId());
        });
        List<Long> teamIds = teams.stream().map(CompTeam::getId).toList();
        Map<Long, List<CompTeamMember>> membersByTeam = teamIds.isEmpty() ? Map.of()
                : memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                        .in(CompTeamMember::getTeamId, teamIds)
                        .eq(CompTeamMember::getStatus, ACCEPTED))
                .stream().collect(Collectors.groupingBy(
                        CompTeamMember::getTeamId, LinkedHashMap::new, Collectors.toList()));
        membersByTeam.values().forEach(members -> members.forEach(member -> userSet.add(member.getUserId())));
        Map<Long, CompUser> users = userSet.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userSet).stream()
                .collect(Collectors.toMap(CompUser::getId, Function.identity()));
        Map<Long, CompCollege> colleges = collegeMapper.selectList(null).stream()
                .collect(Collectors.toMap(CompCollege::getId, Function.identity()));
        return new ExportContext(editionMap, competitions, users, colleges, membersByTeam);
    }

    private ExportFile file(String prefix, String label, List<String> headers, List<List<?>> rows) {
        String fileName = prefix + "-" + LocalDate.now() + ".csv";
        return new ExportFile(fileName, label, CsvUtils.build(headers, rows), rows.size());
    }

    private List<String> reviewHeaders() {
        return List.of("竞赛", "届次", "队伍", "已分配", "已完成", "平均分",
                "最低分", "最高分", "专家评分明细", "队伍状态");
    }

    private List<?> row(Object... values) {
        return Arrays.asList(values);
    }

    private record ExportContext(
            Map<Long, CompEdition> editions,
            Map<Long, Competition> competitions,
            Map<Long, CompUser> users,
            Map<Long, CompCollege> colleges,
            Map<Long, List<CompTeamMember>> membersByTeam
    ) {
        private String editionName(Long editionId) {
            CompEdition edition = editions.get(editionId);
            return edition == null ? "" : edition.getEditionName();
        }

        private String competitionName(Long editionId) {
            CompEdition edition = editions.get(editionId);
            if (edition == null) return "";
            Competition competition = competitions.get(edition.getCompetitionId());
            return competition == null ? "" : competition.getName();
        }
    }

    public record ExportFile(String fileName, String label, byte[] content, int rowCount) {
    }
}
