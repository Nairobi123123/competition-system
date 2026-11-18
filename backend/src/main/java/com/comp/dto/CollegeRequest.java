package com.comp.dto;

public record CollegeRequest(
        String name,
        String shortName,
        String dean,
        Boolean enabled
) {
}
