package com.comp.service;

import static com.comp.common.WorkflowCatalog.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompNotice;
import com.comp.entity.CompNoticeTarget;
import com.comp.entity.CompUser;
import com.comp.mapper.CompNoticeMapper;
import com.comp.mapper.CompNoticeTargetMapper;
import com.comp.mapper.CompUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class NoticeService {

    private final CompNoticeMapper noticeMapper;
    private final CompNoticeTargetMapper targetMapper;
    private final CompUserMapper userMapper;

    public Result<List<CompNotice>> list() {
        List<CompNotice> notices = noticeMapper.selectList(new LambdaQueryWrapper<CompNotice>()
                .eq(CompNotice::getStatus, PUBLISHED)
                .orderByDesc(CompNotice::getId));
        if (UserContext.is("SCHOOL_ADMIN")) return Result.ok(notices);
        CompUser user = userMapper.selectById(UserContext.userId());
        if (user == null) return Result.ok(List.of());
        return Result.ok(notices.stream().filter(notice -> canView(notice, user)).toList());
    }

    public Result<List<CompNotice>> all() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看全部通知");
        List<CompNotice> notices = noticeMapper.selectList(
                new LambdaQueryWrapper<CompNotice>().orderByDesc(CompNotice::getId));
        for (CompNotice notice : notices) fillTargets(notice);
        return Result.ok(notices);
    }

    @Transactional
    public Result<CompNotice> create(CompNotice notice) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以发布通知");
        if (notice.getTitle() == null || notice.getTitle().isBlank()) return Result.fail("请填写通知标题");
        notice.setPublisherId(UserContext.userId());
        if (notice.getStatus() == null) notice.setStatus(PUBLISHED);
        noticeMapper.insert(notice);
        insertTargets(notice);
        return Result.ok(notice);
    }

    private boolean canView(CompNotice notice, CompUser user) {
        List<CompNoticeTarget> targets = targetMapper.selectList(
                new LambdaQueryWrapper<CompNoticeTarget>()
                        .eq(CompNoticeTarget::getNoticeId, notice.getId()));
        if (targets.isEmpty()) return true;
        List<String> collegeTargets = targets.stream()
                .filter(target -> "COLLEGE".equals(target.getTargetType()))
                .map(CompNoticeTarget::getTargetValue).toList();
        List<String> majorTargets = targets.stream()
                .filter(target -> "MAJOR".equals(target.getTargetType()))
                .map(CompNoticeTarget::getTargetValue).toList();
        List<String> gradeTargets = targets.stream()
                .filter(target -> "GRADE".equals(target.getTargetType()))
                .map(CompNoticeTarget::getTargetValue).toList();
        boolean collegeMatch = collegeTargets.isEmpty()
                || collegeTargets.contains(String.valueOf(user.getCollegeId()));
        boolean majorMatch = majorTargets.isEmpty() || majorTargets.contains(user.getMajor());
        boolean gradeMatch = gradeTargets.isEmpty() || gradeTargets.contains(user.getGrade());
        return collegeMatch && majorMatch && gradeMatch;
    }

    private void insertTargets(CompNotice notice) {
        if (notice.getTargetCollegeIds() != null) {
            for (Long collegeId : notice.getTargetCollegeIds()) {
                insertTarget(notice.getId(), "COLLEGE", String.valueOf(collegeId));
            }
        }
        if (notice.getTargetMajors() != null) {
            for (String major : notice.getTargetMajors()) insertTarget(notice.getId(), "MAJOR", major);
        }
        if (notice.getTargetGrades() != null) {
            for (String grade : notice.getTargetGrades()) insertTarget(notice.getId(), "GRADE", grade);
        }
    }

    private void insertTarget(Long noticeId, String type, String value) {
        if (value == null || value.isBlank()) return;
        CompNoticeTarget target = new CompNoticeTarget();
        target.setNoticeId(noticeId);
        target.setTargetType(type);
        target.setTargetValue(value.trim());
        targetMapper.insert(target);
    }

    private void fillTargets(CompNotice notice) {
        List<CompNoticeTarget> targets = targetMapper.selectList(
                new LambdaQueryWrapper<CompNoticeTarget>()
                        .eq(CompNoticeTarget::getNoticeId, notice.getId()));
        notice.setTargetCollegeIds(targets.stream()
                .filter(target -> "COLLEGE".equals(target.getTargetType()))
                .map(target -> Long.valueOf(target.getTargetValue())).toList());
        notice.setTargetMajors(targets.stream()
                .filter(target -> "MAJOR".equals(target.getTargetType()))
                .map(CompNoticeTarget::getTargetValue).toList());
        notice.setTargetGrades(targets.stream()
                .filter(target -> "GRADE".equals(target.getTargetType()))
                .map(CompNoticeTarget::getTargetValue).toList());
    }
}
