package com.comp.dto;

public record MajorRequest(
        Long collegeId,
        String name,
        Boolean enabled
) {
}
