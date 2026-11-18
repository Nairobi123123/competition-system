package com.comp.dto;

import com.comp.entity.CompUser;

public record TeamUserView(
        Long id,
        String username,
        String realName,
        Long collegeId,
        String major,
        String grade
) {
    public static TeamUserView from(CompUser user) {
        return new TeamUserView(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getCollegeId(),
                user.getMajor(),
                user.getGrade()
        );
    }
}
