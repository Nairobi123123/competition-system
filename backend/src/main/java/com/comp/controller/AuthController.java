package com.comp.controller;

import com.comp.common.Result;
import com.comp.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public Result<Map<String, Object>> login(@RequestBody Map<String, String> body) {
        return authService.login(body);
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> me() {
        return authService.currentUser();
    }

    @PostMapping("/change-password")
    public Result<?> changePassword(@RequestBody Map<String, String> body) {
        return authService.changePassword(body);
    }
}
