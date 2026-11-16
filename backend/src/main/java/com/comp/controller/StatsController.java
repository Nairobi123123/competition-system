package com.comp.controller;

import com.comp.common.Result;
import com.comp.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatsController {

    private final StatsService statsService;

    @GetMapping("/college")
    public Result<Map<String, Object>> collegeStats() {
        return statsService.collegeStats();
    }

    @GetMapping("/school")
    public Result<Map<String, Object>> schoolStats() {
        return statsService.schoolStats();
    }
}
