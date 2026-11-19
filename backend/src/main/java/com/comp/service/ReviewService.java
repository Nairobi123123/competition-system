package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
import com.comp.entity.*;
import com.comp.mapper.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReviewService {

    private final CompReviewTaskMapper reviewMapper;
    private final CompTeamMapper teamMapper;
    private final CompWorkMapper workMapper;
    private final CompUserMapper userMapper;
    private final CompEditionMapper editionMapper;
    private final CompetitionMapper competitionMapper;
    private final CompAuditLogMapper auditLogMapper;
    private final WorkflowService workflowService;
    private final RuleVersionService ruleVersionService;

    public Result<List<Map<String, Object>>> myTasks() {
        if (!UserContext.is("EXPERT")) return Result.fail("仅评审专家可以查看评审任务");
        List<CompReviewTask> tasks = reviewMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getExpertId, UserContext.userId())
                .ne(CompReviewTask::getStatus, VOIDED)
                .orderByDesc(CompReviewTask::getId));
        return Result.ok(tasks.stream().map(this::taskMap).collect(Collectors.toList()));
    }

    public Result<PageResult<Map<String, Object>>> myTasksPage(int page, int size) {
        if (!UserContext.is("EXPERT")) return Result.fail("仅评审专家可以查看评审任务");
        Page<CompReviewTask> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        reviewMapper.selectPage(paging, new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getExpertId, UserContext.userId())
                .ne(CompReviewTask::getStatus, VOIDED)
                .orderByDesc(CompReviewTask::getId));
        return Result.ok(PageResult.of(
                paging.getRecords().stream().map(this::taskMap).toList(), paging));
    }

    public Result<List<UserView>> experts() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以分配评审任务");
        return Result.ok(userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, "EXPERT")
                .eq(CompUser::getStatus, 1)
                .orderByAsc(CompUser::getId)).stream().map(UserView::from).toList());
    }

    public Result<List<Map<String, Object>>> unassigned() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以分配评审任务");
        List<CompWork> works = workMapper.selectList(new LambdaQueryWrapper<CompWork>()
                .isNotNull(CompWork::getFilePath)
                .orderByDesc(CompWork::getSubmitTime));
        List<Map<String, Object>> result = new ArrayList<>();
        for (CompWork work : works) {
            CompTeam team = teamMapper.selectById(work.getTeamId());
            if (team == null || !APPROVED.equals(team.getStatus())) continue;
            int requiredCount = requiredExpertCount(team);
            List<CompReviewTask> tasks = activeTasks(work.getTeamId());
            if (tasks.size() >= requiredCount) continue;
            List<UserView> assignedExperts = tasks.stream()
                    .map(task -> userMapper.selectById(task.getExpertId()))
                    .filter(Objects::nonNull)
                    .map(UserView::from)
                    .toList();
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("teamId", team.getId());
            row.put("teamName", team.getTeamName());
            row.put("editionId", team.getEditionId());
            row.put("workTitle", work.getWorkTitle());
            row.put("fileName", work.getFileName());
            row.put("version", work.getVersion());
            row.put("submitTime", work.getSubmitTime());
            row.put("assignedCount", tasks.size());
            row.put("completedCount", tasks.stream()
                    .filter(task -> COMPLETED.equals(task.getStatus())).count());
            row.put("requiredCount", requiredCount);
            row.put("assignedExpertIds", tasks.stream().map(CompReviewTask::getExpertId).toList());
            row.put("assignedExpertNames", assignedExperts.stream().map(UserView::realName).toList());
            result.add(row);
        }
        return Result.ok(result);
    }

    public Result<List<Map<String, Object>>> assignments() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看评审分配记录");
        List<CompReviewTask> tasks = reviewMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .orderByDesc(CompReviewTask::getCreateTime)
                .orderByDesc(CompReviewTask::getId));
        if (tasks.isEmpty()) return Result.ok(List.of());

        Set<Long> taskIds = tasks.stream().map(CompReviewTask::getId).collect(Collectors.toSet());
        List<CompAuditLog> logs = auditLogMapper.selectList(new LambdaQueryWrapper<CompAuditLog>()
                .eq(CompAuditLog::getBizType, "REVIEW")
                .eq(CompAuditLog::getAction, "分配评审任务")
                .in(CompAuditLog::getBizId, taskIds)
                .orderByDesc(CompAuditLog::getId));
        Map<Long, CompAuditLog> latestAssignmentLogs = new LinkedHashMap<>();
        for (CompAuditLog log : logs) {
            latestAssignmentLogs.putIfAbsent(log.getBizId(), log);
        }

        Set<Long> userIds = tasks.stream().map(CompReviewTask::getExpertId).collect(Collectors.toSet());
        userIds.addAll(latestAssignmentLogs.values().stream().map(CompAuditLog::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        Map<Long, CompUser> users = userIds.isEmpty() ? Map.of()
                : userMapper.selectBatchIds(userIds).stream()
                .collect(Collectors.toMap(CompUser::getId, item -> item));

        Set<Long> teamIds = tasks.stream().map(CompReviewTask::getTeamId).collect(Collectors.toSet());
        Map<Long, CompTeam> teams = teamMapper.selectBatchIds(teamIds).stream()
                .collect(Collectors.toMap(CompTeam::getId, item -> item));
        Set<Long> editionIds = teams.values().stream().map(CompTeam::getEditionId)
                .collect(Collectors.toSet());
        Map<Long, CompEdition> editions = editionMapper.selectBatchIds(editionIds).stream()
                .collect(Collectors.toMap(CompEdition::getId, item -> item));
        Set<Long> competitionIds = editions.values().stream().map(CompEdition::getCompetitionId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Competition> competitions = competitionIds.isEmpty() ? Map.of()
                : competitionMapper.selectBatchIds(competitionIds).stream()
                .collect(Collectors.toMap(Competition::getId, item -> item));
        Map<Long, CompWork> works = workMapper.selectList(new LambdaQueryWrapper<CompWork>()
                        .in(CompWork::getTeamId, teamIds)).stream()
                .collect(Collectors.toMap(CompWork::getTeamId, item -> item));

        return Result.ok(tasks.stream().map(task -> {
            CompAuditLog assignmentLog = latestAssignmentLogs.get(task.getId());
            CompUser expert = users.get(task.getExpertId());
            CompUser assigner = assignmentLog == null ? null : users.get(assignmentLog.getUserId());
            CompTeam team = teams.get(task.getTeamId());
            CompEdition edition = team == null ? null : editions.get(team.getEditionId());
            Competition competition = edition == null ? null
                    : competitions.get(edition.getCompetitionId());
            CompWork work = works.get(task.getTeamId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("taskId", task.getId());
            row.put("teamId", task.getTeamId());
            row.put("teamName", team == null ? "参赛队伍" : team.getTeamName());
            row.put("editionId", task.getEditionId());
            row.put("editionName", edition == null ? "届次信息待补全" : edition.getEditionName());
            row.put("competitionName", competition == null ? "竞赛信息待补全" : competition.getName());
            row.put("workTitle", work == null ? "作品信息待补全" : work.getWorkTitle());
            row.put("expertId", task.getExpertId());
            row.put("expertName", expert == null ? "评审专家" : expert.getRealName());
            row.put("assignedBy", assignmentLog == null ? null : assignmentLog.getUserId());
            row.put("assignedByName", assigner == null ? "系统/历史数据" : assigner.getRealName());
            row.put("assignedAt", assignmentLog == null ? task.getCreateTime() : assignmentLog.getCreateTime());
            row.put("status", task.getStatus());
            row.put("score", task.getScore());
            row.put("submitTime", task.getSubmitTime());
            return row;
        }).toList());
    }

    @Transactional
    public Result<?> assign(Map<String, Object> body) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以分配评审任务");
        Long teamId = longValue(body.get("teamId"));
        Long expertId = longValue(body.get("expertId"));
        if (teamId == null || expertId == null) return Result.fail("请选择作品和评审专家");
        CompTeam team = teamMapper.selectByIdForUpdate(teamId);
        CompUser expert = userMapper.selectById(expertId);
        CompWork work = workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, teamId));
        if (team == null || work == null || work.getFilePath() == null
                || work.getFilePath().isBlank()) {
            return Result.fail("作品尚未提交，不能分配评审");
        }
        if (!APPROVED.equals(team.getStatus())) {
            return Result.fail("仅学院审核通过且尚未推荐的队伍可以分配评审");
        }
        if (expert == null || !Objects.equals(expert.getUserType(), "EXPERT")
                || Objects.equals(expert.getStatus(), 0)) {
            return Result.fail("评审专家不存在或已停用");
        }
        if (Objects.equals(team.getTeacherId(), expertId)) {
            return Result.fail("指导教师不能评审自己指导的队伍");
        }
        int requiredCount = requiredExpertCount(team);
        List<CompReviewTask> activeTasks = activeTasks(teamId);
        if (activeTasks.size() >= requiredCount) {
            return Result.fail("该作品已达到配置的评审专家人数");
        }
        CompReviewTask existing = reviewMapper.selectOne(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .eq(CompReviewTask::getExpertId, expertId)
                .last("limit 1"));
        if (existing != null && !VOIDED.equals(existing.getStatus())) {
            return Result.fail("该作品已经分配给此专家");
        }
        CompReviewTask task = existing == null ? new CompReviewTask() : existing;
        task.setEditionId(team.getEditionId());
        task.setExpertId(expertId);
        task.setTeamId(teamId);
        task.setStatus(PENDING);
        task.setScore(null);
        task.setComment(null);
        task.setCreateTime(LocalDateTime.now());
        task.setSubmitTime(null);
        if (existing == null) reviewMapper.insert(task);
        else reviewMapper.updateById(task);
        workflowService.notify(expertId, "新的评审任务",
                "作品“" + work.getWorkTitle() + "”等待评审", "REVIEW", task.getId());
        workflowService.record("分配评审任务", "REVIEW", task.getId(),
                "为队伍“" + team.getTeamName() + "”分配评审专家：" + expert.getRealName());
        return Result.ok(task);
    }

    @Transactional
    public Result<?> submit(Long taskId, Map<String, Object> body) {
        if (!UserContext.is("EXPERT")) return Result.fail("仅评审专家可以提交评分");
        CompReviewTask task = reviewMapper.selectByIdForUpdate(taskId);
        if (task == null) return Result.fail("评审任务不存在");
        if (!Objects.equals(task.getExpertId(), UserContext.userId())) return Result.fail("无权处理该评审任务");
        if (!PENDING.equals(task.getStatus())) return Result.fail("评分已提交，不能重复修改");
        CompTeam team = teamMapper.selectById(task.getTeamId());
        if (team == null || !APPROVED.equals(team.getStatus())) {
            return Result.fail("队伍当前不在专家评审环节");
        }
        BigDecimal score;
        try {
            score = new BigDecimal(body.get("score").toString());
        } catch (Exception e) {
            return Result.fail("请填写有效评分");
        }
        if (score.compareTo(BigDecimal.ZERO) < 0 || score.compareTo(new BigDecimal("100")) > 0) {
            return Result.fail("评分必须在 0 至 100 之间");
        }
        String comment = body.get("comment") == null ? "" : body.get("comment").toString().trim();
        if (comment.isBlank()) return Result.fail("请填写评审意见");
        task.setScore(score);
        task.setComment(comment);
        task.setStatus(COMPLETED);
        task.setSubmitTime(LocalDateTime.now());
        reviewMapper.updateById(task);
        List<CompReviewTask> activeTasks = activeTasks(team.getId());
        int requiredCount = requiredExpertCount(team);
        long completedCount = activeTasks.stream()
                .filter(item -> COMPLETED.equals(item.getStatus()))
                .count();
        if (completedCount >= requiredCount) {
            workflowService.notify(team.getLeaderId(), "专家评审已完成",
                    "队伍“" + team.getTeamName() + "”的全部专家评审已完成，等待学校推荐",
                    "REVIEW", task.getId());
            if (team.getTeacherId() != null) {
                workflowService.notify(team.getTeacherId(), "指导队伍评审已完成",
                        "队伍“" + team.getTeamName() + "”的全部专家评审已完成，等待学校推荐",
                        "REVIEW", task.getId());
            }
            workflowService.notifyRole("SCHOOL_ADMIN", null, "评审完成待校级推荐",
                    "队伍“" + team.getTeamName() + "”的全部专家评审已完成，请进行校级推荐",
                    "REVIEW", task.getId());
        }
        workflowService.record("提交评分", "REVIEW", task.getId(),
                "专家完成评分：" + score + "（" + completedCount + "/" + requiredCount + "）");
        return Result.ok();
    }

    private Map<String, Object> taskMap(CompReviewTask task) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", task.getId());
        row.put("editionId", task.getEditionId());
        row.put("teamId", task.getTeamId());
        row.put("status", task.getStatus());
        row.put("score", task.getScore());
        row.put("comment", task.getComment());
        row.put("submitTime", task.getSubmitTime());
        CompTeam team = teamMapper.selectById(task.getTeamId());
        row.put("teamName", team == null ? "参赛队伍" : team.getTeamName());
        CompWork work = workMapper.selectOne(
                new LambdaQueryWrapper<CompWork>().eq(CompWork::getTeamId, task.getTeamId()));
        row.put("workTitle", work == null ? "未提交作品" : work.getWorkTitle());
        row.put("fileName", work == null ? null : work.getFileName());
        row.put("workVersion", work == null ? null : work.getVersion());
        row.put("hasFile", work != null && work.getFilePath() != null);
        return row;
    }

    private List<CompReviewTask> activeTasks(Long teamId) {
        return reviewMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getTeamId, teamId)
                .in(CompReviewTask::getStatus, PENDING, COMPLETED)
                .orderByAsc(CompReviewTask::getId));
    }

    private int requiredExpertCount(CompTeam team) {
        RuleVersionService.RuleSnapshot rule = ruleVersionService.teamRule(
                team.getEditionId(), team.getRuleVersionId());
        return Math.max(1, rule.reviewExpertCount());
    }

    private Long longValue(Object value) {
        if (value == null) return null;
        if (value instanceof Number number) return number.longValue();
        try {
            return Long.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
