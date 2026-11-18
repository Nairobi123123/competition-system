package com.comp.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.dto.PageResult;
import com.comp.entity.CompMessage;
import com.comp.mapper.CompMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.util.List;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final CompMessageMapper messageMapper;

    public Result<List<CompMessage>> my() {
        return Result.ok(messageMapper.selectList(new LambdaQueryWrapper<CompMessage>()
                .eq(CompMessage::getUserId, UserContext.userId())
                .orderByDesc(CompMessage::getId)));
    }

    public Result<PageResult<CompMessage>> myPage(int page, int size) {
        Page<CompMessage> paging = new Page<>(Math.max(1, page), Math.max(1, Math.min(size, 100)));
        messageMapper.selectPage(paging, new LambdaQueryWrapper<CompMessage>()
                .eq(CompMessage::getUserId, UserContext.userId())
                .orderByDesc(CompMessage::getId));
        return Result.ok(PageResult.of(paging.getRecords(), paging));
    }

    public Result<Long> unreadCount() {
        return Result.ok(messageMapper.selectCount(new LambdaQueryWrapper<CompMessage>()
                .eq(CompMessage::getUserId, UserContext.userId())
                .eq(CompMessage::getIsRead, 0)));
    }

    public Result<?> read(Long id) {
        CompMessage message = messageMapper.selectById(id);
        if (message != null && message.getUserId().equals(UserContext.userId())) {
            message.setIsRead(1);
            messageMapper.updateById(message);
        }
        return Result.ok();
    }

    public Result<?> readAll() {
        List<CompMessage> list = messageMapper.selectList(new LambdaQueryWrapper<CompMessage>()
                .eq(CompMessage::getUserId, UserContext.userId())
                .eq(CompMessage::getIsRead, 0));
        for (CompMessage message : list) {
            message.setIsRead(1);
            messageMapper.updateById(message);
        }
        return Result.ok();
    }
}
