package com.comp.service;

import com.comp.common.UserContext;
import com.comp.entity.CompAuditLog;
import com.comp.entity.CompMessage;
import com.comp.mapper.CompAuditLogMapper;
import com.comp.mapper.CompMessageMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class WorkflowService {

    private final CompAuditLogMapper logMapper;
    private final CompMessageMapper messageMapper;

    public void record(String action, String bizType, Long bizId, String detail) {
        CompAuditLog log = new CompAuditLog();
        log.setUserId(UserContext.userId());
        log.setAction(action);
        log.setBizType(bizType);
        log.setBizId(bizId);
        log.setDetail(detail);
        log.setIp(UserContext.get() == null ? null : UserContext.get().ip());
        logMapper.insert(log);
    }

    public void notify(Long userId, String title, String content, String type, Long refId) {
        if (userId == null) return;
        CompMessage message = new CompMessage();
        message.setUserId(userId);
        message.setTitle(title);
        message.setContent(content);
        message.setType(type);
        message.setRefId(refId);
        message.setIsRead(0);
        messageMapper.insert(message);
    }
}
