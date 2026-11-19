package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.BusinessPolicy;
import com.comp.entity.CompAward;
import com.comp.entity.CompCreditApp;
import com.comp.entity.CompEdition;
import com.comp.entity.CompEditionScope;
import com.comp.entity.CompFundApp;
import com.comp.entity.CompMessage;
import com.comp.entity.CompReminderRecord;
import com.comp.entity.CompReviewTask;
import com.comp.entity.CompTeam;
import com.comp.entity.CompTeamMember;
import com.comp.entity.CompUser;
import com.comp.entity.CompWork;
import com.comp.mapper.CompAwardMapper;
import com.comp.mapper.CompCreditAppMapper;
import com.comp.mapper.CompEditionMapper;
import com.comp.mapper.CompEditionScopeMapper;
import com.comp.mapper.CompFundAppMapper;
import com.comp.mapper.CompMessageMapper;
import com.comp.mapper.CompReminderRecordMapper;
import com.comp.mapper.CompReviewTaskMapper;
import com.comp.mapper.CompTeamMapper;
import com.comp.mapper.CompTeamMemberMapper;
import com.comp.mapper.CompUserMapper;
import com.comp.mapper.CompWorkMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
@Slf4j
public class ReminderService {

    private final CompEditionMapper editionMapper;
    private final CompEditionScopeMapper scopeMapper;
    private final CompTeamMapper teamMapper;
    private final CompTeamMemberMapper memberMapper;
    private final CompUserMapper userMapper;
    private final CompReviewTaskMapper reviewMapper;
    private final CompWorkMapper workMapper;
    private final CompAwardMapper awardMapper;
    private final CompCreditAppMapper creditMapper;
    private final CompFundAppMapper fundMapper;
    private final CompMessageMapper messageMapper;
    private final CompReminderRecordMapper reminderMapper;
    private final PlatformTransactionManager transactionManager;
    private final ReentrantLock runLock = new ReentrantLock();

    @Scheduled(cron = "${app.reminder.cron:0 0 8 * * *}")
    public void scheduledRun() {
        runAll();
    }

    public Map<String, Integer> runAll() {
        if (!runLock.tryLock()) {
            return Map.of("skipped", 1, "errors", 0);
        }
        Map<String, Integer> counts = new LinkedHashMap<>();
        int[] errors = {0};
        try {
            runCategory(counts, errors, "registrationDeadline", this::remindRegistrationDeadlines);
            runCategory(counts, errors, "workDeadline", this::remindWorkDeadlines);
            runCategory(counts, errors, "pendingTeacher", this::remindPendingTeachers);
            runCategory(counts, errors, "pendingCollege", this::remindPendingCollege);
            runCategory(counts, errors, "pendingReview", this::remindPendingReviews);
            runCategory(counts, errors, "pendingAward", this::remindPendingAwards);
            runCategory(counts, errors, "pendingCredit", this::remindPendingCredits);
            runCategory(counts, errors, "pendingFund", this::remindPendingFunds);
            counts.put("errors", errors[0]);
            return counts;
        } finally {
            runLock.unlock();
        }
    }

    public List<CompReminderRecord> logs() {
        return reminderMapper.selectList(new LambdaQueryWrapper<CompReminderRecord>()
                .orderByDesc(CompReminderRecord::getId)
                .last("limit 200"));
    }

    private void runCategory(Map<String, Integer> counts, int[] errors,
                             String name, Supplier<Integer> category) {
        try {
            TransactionTemplate transaction = new TransactionTemplate(transactionManager);
            Integer count = transaction.execute(status -> category.get());
            counts.put(name, count == null ? 0 : count);
        } catch (Exception exception) {
            errors[0]++;
            counts.put(name, 0);
            log.error("提醒任务执行失败，类别={}", name, exception);
        }
    }

    private int remindRegistrationDeadlines() {
        int count = 0;
        LocalDate today = LocalDate.now();
        for (CompEdition edition : editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                .eq(CompEdition::getStatus, REGISTERING))) {
            long days = daysUntil(edition.getRegisterEnd(), today);
            if (!BusinessPolicy.REGISTRATION_REMIND_DAYS.contains(days)) continue;
            for (CompUser student : eligibleStudents(edition)) {
                count += notifyOnce("REG_DEADLINE", edition.getId(), student.getId(),
                        "竞赛报名即将截止",
                        "“" + edition.getEditionName() + "”报名将在 " + days + " 天后截止",
                        "SYSTEM");
            }
        }
        return count;
    }

    private int remindWorkDeadlines() {
        int count = 0;
        LocalDate today = LocalDate.now();
        for (CompEdition edition : editionMapper.selectList(new LambdaQueryWrapper<CompEdition>()
                .in(CompEdition::getStatus, REGISTERING, IN_PROGRESS))) {
            long days = daysUntil(edition.getWorkEnd(), today);
            if (!BusinessPolicy.REGISTRATION_REMIND_DAYS.contains(days)) continue;
            List<CompTeam> teams = teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                    .eq(CompTeam::getEditionId, edition.getId())
                    .in(CompTeam::getStatus, APPROVED, RECOMMENDED));
            for (CompTeam team : teams) {
                if (workMapper.selectCount(new LambdaQueryWrapper<CompWork>()
                        .eq(CompWork::getTeamId, team.getId())) > 0) continue;
                for (Long userId : acceptedMemberIds(team.getId())) {
                    count += notifyOnce("WORK_DEADLINE", edition.getId(), userId,
                            "作品提交即将截止",
                            "队伍“" + team.getTeamName() + "”尚未提交作品，距截止还有 " + days + " 天",
                            "SYSTEM");
                }
            }
        }
        return count;
    }

    private int remindPendingTeachers() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.TEACHER_REMIND_DAYS);
        for (CompTeam team : teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getStatus, PENDING_TEACHER)
                .and(wrapper -> wrapper.isNull(CompTeam::getStatusChangedAt)
                        .or().le(CompTeam::getStatusChangedAt, threshold)))) {
            count += notifyOnce(PENDING_TEACHER, team.getId(), team.getTeacherId(),
                    "指导邀请待确认",
                    "队伍“" + team.getTeamName() + "”等待你确认指导",
                    "REG");
        }
        return count;
    }

    private int remindPendingCollege() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.COLLEGE_REMIND_DAYS);
        for (CompTeam team : teamMapper.selectList(new LambdaQueryWrapper<CompTeam>()
                .eq(CompTeam::getStatus, PENDING_COLLEGE)
                .and(wrapper -> wrapper.isNull(CompTeam::getStatusChangedAt)
                        .or().le(CompTeam::getStatusChangedAt, threshold)))) {
            for (CompUser admin : activeUsers("COLLEGE_ADMIN", team.getCollegeId())) {
                count += notifyOnce(PENDING_COLLEGE, team.getId(), admin.getId(),
                        "报名审核待处理",
                        "队伍“" + team.getTeamName() + "”已等待学院审核超过 3 天",
                        "REG");
            }
        }
        return count;
    }

    private int remindPendingReviews() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.REVIEW_REMIND_DAYS);
        for (CompReviewTask task : reviewMapper.selectList(new LambdaQueryWrapper<CompReviewTask>()
                .eq(CompReviewTask::getStatus, PENDING)
                .and(wrapper -> wrapper.isNull(CompReviewTask::getCreateTime)
                        .or().le(CompReviewTask::getCreateTime, threshold)))) {
            CompTeam team = teamMapper.selectById(task.getTeamId());
            count += notifyOnce("PENDING_REVIEW", task.getId(), task.getExpertId(),
                    "评审任务待完成",
                    "作品“" + (team == null ? "参赛作品" : team.getTeamName()) + "”等待评分",
                    "REVIEW");
        }
        return count;
    }

    private int remindPendingAwards() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.AWARD_REMIND_DAYS);
        for (CompAward award : awardMapper.selectList(new LambdaQueryWrapper<CompAward>()
                .in(CompAward::getStatus, PENDING_COLLEGE, PENDING_SCHOOL)
                .and(wrapper -> wrapper.isNull(CompAward::getStatusChangedAt)
                        .or().le(CompAward::getStatusChangedAt, threshold)))) {
            CompTeam team = teamMapper.selectById(award.getTeamId());
            if (team == null) continue;
            String type = PENDING_COLLEGE.equals(award.getStatus()) ? "COLLEGE_ADMIN" : "SCHOOL_ADMIN";
            Long collegeId = "COLLEGE_ADMIN".equals(type) ? team.getCollegeId() : null;
            for (CompUser admin : activeUsers(type, collegeId)) {
                count += notifyOnce("PENDING_AWARD_" + award.getStatus(), award.getId(), admin.getId(),
                        "获奖核验待处理",
                        "队伍“" + team.getTeamName() + "”的获奖信息等待审核",
                        "AWARD");
            }
        }
        return count;
    }

    private int remindPendingCredits() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.CREDIT_REMIND_DAYS);
        for (CompCreditApp credit : creditMapper.selectList(new LambdaQueryWrapper<CompCreditApp>()
                .in(CompCreditApp::getStatus, PENDING_COLLEGE, PENDING_SCHOOL)
                .and(wrapper -> wrapper.isNull(CompCreditApp::getStatusChangedAt)
                        .or().le(CompCreditApp::getStatusChangedAt, threshold)))) {
            if (PENDING_COLLEGE.equals(credit.getStatus())) {
                CompUser student = userMapper.selectById(credit.getUserId());
                for (CompUser admin : activeUsers("COLLEGE_ADMIN",
                        student == null ? null : student.getCollegeId())) {
                    count += notifyOnce("PENDING_CREDIT_COLLEGE", credit.getId(), admin.getId(),
                            "学分申请待审核", "学生学分申请等待学院审核", "CREDIT");
                }
            } else {
                for (CompUser admin : activeUsers("SCHOOL_ADMIN", null)) {
                    count += notifyOnce("PENDING_CREDIT_SCHOOL", credit.getId(), admin.getId(),
                            "学分申请待终审", "学分申请等待学校终审", "CREDIT");
                }
            }
        }
        return count;
    }

    private int remindPendingFunds() {
        int count = 0;
        LocalDateTime threshold = LocalDateTime.now().minusDays(BusinessPolicy.FUND_REMIND_DAYS);
        for (CompFundApp fund : fundMapper.selectList(new LambdaQueryWrapper<CompFundApp>()
                .in(CompFundApp::getStatus, PENDING_TEACHER, PENDING_COLLEGE, PENDING_SCHOOL)
                .and(wrapper -> wrapper.isNull(CompFundApp::getStatusChangedAt)
                        .or().le(CompFundApp::getStatusChangedAt, threshold)))) {
            CompTeam team = teamMapper.selectById(fund.getTeamId());
            if (team == null) continue;
            List<CompUser> recipients = new ArrayList<>();
            if (PENDING_TEACHER.equals(fund.getStatus()) && team.getTeacherId() != null) {
                CompUser teacher = userMapper.selectById(team.getTeacherId());
                if (teacher != null) recipients.add(teacher);
            } else if (PENDING_COLLEGE.equals(fund.getStatus())) {
                recipients.addAll(activeUsers("COLLEGE_ADMIN", team.getCollegeId()));
            } else if (PENDING_SCHOOL.equals(fund.getStatus())) {
                recipients.addAll(activeUsers("SCHOOL_ADMIN", null));
            }
            for (CompUser recipient : recipients) {
                if (recipient == null) continue;
                count += notifyOnce("PENDING_FUND_" + fund.getStatus(), fund.getId(), recipient.getId(),
                        "经费申请待审批",
                        "队伍“" + team.getTeamName() + "”的经费申请等待审批",
                        "FUND");
            }
        }
        return count;
    }

    private int notifyOnce(String type, Long bizId, Long userId, String title,
                           String content, String messageType) {
        if (bizId == null || userId == null) return 0;
        LocalDate today = LocalDate.now();
        long exists = reminderMapper.selectCount(new LambdaQueryWrapper<CompReminderRecord>()
                .eq(CompReminderRecord::getReminderType, type)
                .eq(CompReminderRecord::getBizId, bizId)
                .eq(CompReminderRecord::getUserId, userId)
                .eq(CompReminderRecord::getRemindDate, today));
        if (exists > 0) return 0;

        CompMessage message = new CompMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(messageType);
        message.setRefId(bizId);
        message.setIsRead(0);
        message.setCreateTime(LocalDateTime.now());
        messageMapper.insert(message);

        CompReminderRecord record = new CompReminderRecord();
        record.setReminderType(type);
        record.setBizId(bizId);
        record.setUserId(userId);
        record.setRemindDate(today);
        record.setStatus("SENT");
        record.setMessage(content);
        record.setCreateTime(LocalDateTime.now());
        reminderMapper.insert(record);
        return 1;
    }

    private List<CompUser> eligibleStudents(CompEdition edition) {
        List<CompEditionScope> scopes = scopeMapper.selectList(
                new LambdaQueryWrapper<CompEditionScope>()
                        .eq(CompEditionScope::getEditionId, edition.getId()));
        Set<String> colleges = scopeValues(scopes, "COLLEGE");
        Set<String> majors = scopeValues(scopes, "MAJOR");
        Set<String> grades = scopeValues(scopes, "GRADE");
        return userMapper.selectList(new LambdaQueryWrapper<CompUser>()
                        .eq(CompUser::getUserType, "STUDENT")
                        .eq(CompUser::getStatus, 1))
                .stream()
                .filter(user -> colleges.isEmpty()
                        || colleges.contains(String.valueOf(user.getCollegeId())))
                .filter(user -> majors.isEmpty() || majors.contains(user.getMajor()))
                .filter(user -> grades.isEmpty() || grades.contains(user.getGrade()))
                .toList();
    }

    private Set<String> scopeValues(List<CompEditionScope> scopes, String type) {
        return scopes.stream().filter(scope -> type.equals(scope.getScopeType()))
                .map(CompEditionScope::getScopeValue)
                .collect(java.util.stream.Collectors.toSet());
    }

    private List<Long> acceptedMemberIds(Long teamId) {
        return memberMapper.selectList(new LambdaQueryWrapper<CompTeamMember>()
                        .eq(CompTeamMember::getTeamId, teamId)
                        .eq(CompTeamMember::getStatus, ACCEPTED))
                .stream().map(CompTeamMember::getUserId).toList();
    }

    private List<CompUser> activeUsers(String userType, Long collegeId) {
        LambdaQueryWrapper<CompUser> query = new LambdaQueryWrapper<CompUser>()
                .eq(CompUser::getUserType, userType)
                .eq(CompUser::getStatus, 1);
        if (collegeId != null) query.eq(CompUser::getCollegeId, collegeId);
        return userMapper.selectList(query);
    }

    private long daysUntil(LocalDateTime deadline, LocalDate today) {
        if (deadline == null) return Long.MAX_VALUE;
        return ChronoUnit.DAYS.between(today, deadline.toLocalDate());
    }
}
