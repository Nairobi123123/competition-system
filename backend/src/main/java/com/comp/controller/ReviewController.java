package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.UserView;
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

    @GetMapping("/experts")
    public Result<List<UserView>> experts() {
        return reviewService.experts();
    }

    @GetMapping("/unassigned")
    public Result<List<Map<String, Object>>> unassigned() {
        return reviewService.unassigned();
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
