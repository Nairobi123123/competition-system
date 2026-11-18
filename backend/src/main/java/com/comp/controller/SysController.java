package com.comp.controller;

import com.comp.common.Result;
import com.comp.dto.UserView;
import com.comp.dto.PageResult;
import com.comp.entity.CompUser;
import com.comp.service.SysService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/sys")
@RequiredArgsConstructor
public class SysController {

    private final SysService sysService;

    @GetMapping("/org")
    public Result<List<Map<String, Object>>> org() {
        return sysService.org();
    }

    @GetMapping("/users")
    public Result<List<UserView>> users(@RequestParam(required = false) String type,
                                        @RequestParam(required = false) String keyword) {
        return sysService.users(type, keyword);
    }

    @PostMapping("/user")
    public Result<Map<String, Object>> createUser(@RequestBody CompUser user) {
        return sysService.createUser(user);
    }

    @PostMapping("/user/{id}/toggle")
    public Result<?> toggleUser(@PathVariable Long id, @RequestParam Integer status) {
        return sysService.toggleUser(id, status);
    }

    @PostMapping("/user/{id}/reset-pwd")
    public Result<Map<String, String>> resetPwd(@PathVariable Long id) {
        return sysService.resetPwd(id);
    }

    @GetMapping("/dict")
    public Result<Map<String, List<String>>> dict() {
        return sysService.dict();
    }

    @GetMapping("/logs")
    public Result<List<Map<String, Object>>> logs() {
        return sysService.logs();
    }

    @GetMapping("/logs/page")
    public Result<PageResult<Map<String, Object>>> logsPage(@RequestParam(defaultValue = "1") int page,
                                                            @RequestParam(defaultValue = "20") int size) {
        return sysService.logsPage(page, size);
    }
}
