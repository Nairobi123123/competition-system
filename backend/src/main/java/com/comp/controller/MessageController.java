package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.PageResult;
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

    @GetMapping("/my/page")
    public Result<PageResult<CompMessage>> myPage(@RequestParam(defaultValue = "1") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return messageService.myPage(page, size);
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
