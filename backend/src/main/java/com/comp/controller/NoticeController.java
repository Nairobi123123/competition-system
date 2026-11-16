package com.comp.controller;

import com.comp.common.Result;
import com.comp.entity.CompNotice;
import com.comp.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/notice")
@RequiredArgsConstructor
public class NoticeController {

    private final NoticeService noticeService;

    @GetMapping("/list")
    public Result<List<CompNotice>> list() {
        return noticeService.list();
    }

    @GetMapping("/all")
    public Result<List<CompNotice>> all() {
        return noticeService.all();
    }

    @PostMapping
    public Result<CompNotice> create(@RequestBody CompNotice notice) {
        return noticeService.create(notice);
    }
}
