package com.comp.controller;

import com.comp.common.Result;
import com.comp.service.TeacherService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/teacher")
@RequiredArgsConstructor
public class TeacherController {

    private final TeacherService teacherService;

    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        return teacherService.stats();
    }

    @GetMapping("/my-teams")
    public Result<List<Map<String, Object>>> myTeams() {
        return teacherService.myTeams();
    }

    @GetMapping("/works")
    public Result<List<Map<String, Object>>> works() {
        return teacherService.works();
    }

    @GetMapping("/achievements")
    public Result<List<Map<String, Object>>> achievements() {
        return teacherService.achievements();
    }
}
