package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompNotice;
import com.comp.mapper.CompNoticeMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class NoticeService {

    private final CompNoticeMapper noticeMapper;

    public Result<List<CompNotice>> list() {
        return Result.ok(noticeMapper.selectList(new LambdaQueryWrapper<CompNotice>()
                .eq(CompNotice::getStatus, "PUBLISHED")
                .orderByDesc(CompNotice::getId)));
    }

    public Result<List<CompNotice>> all() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看全部通知");
        return Result.ok(noticeMapper.selectList(
                new LambdaQueryWrapper<CompNotice>().orderByDesc(CompNotice::getId)));
    }

    public Result<CompNotice> create(CompNotice notice) {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以发布通知");
        if (notice.getTitle() == null || notice.getTitle().isBlank()) return Result.fail("请填写通知标题");
        notice.setPublisherId(UserContext.userId());
        if (notice.getStatus() == null) notice.setStatus("PUBLISHED");
        noticeMapper.insert(notice);
        return Result.ok(notice);
    }
}
