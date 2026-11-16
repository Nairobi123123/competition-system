package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompMessage;
import com.comp.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/message")
@RequiredArgsConstructor
public class MessageController {

    private final MessageService messageService;

    @GetMapping("/my")
    public Result<List<CompMessage>> my() {
        return messageService.my();
    }

    @GetMapping("/unread-count")
    public Result<Long> unreadCount() {
        return messageService.unreadCount();
    }

    @PostMapping("/{id}/read")
    public Result<?> read(@PathVariable Long id) {
        return messageService.read(id);
    }

    @PostMapping("/read-all")
    public Result<?> readAll() {
        return messageService.readAll();
    }
}
