package com.comp.dto;

import java.util.List;

public record PageResult<T>(
        List<T> records,
        long total,
        int page,
        int size,
        int totalPages,
        boolean hasNext
) {
    public static <T> PageResult<T> of(List<T> records, long total, int page, int size) {
        int normalizedPage = Math.max(1, page);
        int normalizedSize = Math.max(1, Math.min(size, 100));
        int totalPages = total == 0 ? 0 : (int) ((total + normalizedSize - 1) / normalizedSize);
        return new PageResult<>(
                records,
                total,
                normalizedPage,
                normalizedSize,
                totalPages,
                normalizedPage < totalPages
        );
    }

    public static <T> PageResult<T> of(List<T> records, com.baomidou.mybatisplus.extension.plugins.pagination.Page<?> page) {
        return of(records, page.getTotal(), (int) page.getCurrent(), (int) page.getSize());
    }
}
