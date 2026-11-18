package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
import com.comp.entity.CompUser;
import com.comp.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/review")
@RequiredArgsConstructor
public class ReviewController {

    private final ReviewService reviewService;

    @GetMapping("/my")
    public Result<List<Map<String, Object>>> myTasks() {
        return reviewService.myTasks();
    }

    @GetMapping("/my/page")
    public Result<PageResult<Map<String, Object>>> myTasksPage(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reviewService.myTasksPage(page, size);
    }

    @GetMapping("/experts")
    public Result<List<UserView>> experts() {
        return reviewService.experts();
    }

    @GetMapping("/unassigned")
    public Result<List<Map<String, Object>>> unassigned() {
        return reviewService.unassigned();
    }

    @GetMapping("/assignments")
    public Result<List<Map<String, Object>>> assignments() {
        return reviewService.assignments();
    }

    @PostMapping("/assign")
    public Result<?> assign(@RequestBody Map<String, Object> body) {
        return reviewService.assign(body);
    }

    @PostMapping("/{id}/submit")
    public Result<?> submit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return reviewService.submit(id, body);
    }
}
