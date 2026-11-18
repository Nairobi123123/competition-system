package com.comp.controller;

import com.comp.common.Result;
import com.comp.common.UserContext;
import com.comp.entity.CompReminderRecord;
import com.comp.service.ReminderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reminder")
@RequiredArgsConstructor
public class ReminderController {

    private final ReminderService reminderService;

    @PostMapping("/run")
    public Result<Map<String, Integer>> run() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以手动执行提醒");
        return Result.ok(reminderService.runAll());
    }

    @GetMapping("/logs")
    public Result<List<CompReminderRecord>> logs() {
        if (!UserContext.is("SCHOOL_ADMIN")) return Result.fail("仅学校管理员可以查看提醒记录");
        return Result.ok(reminderService.logs());
    }
}
