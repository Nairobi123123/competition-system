package com.comp.dto;

import com.comp.entity.CompUser;

import java.time.LocalDateTime;

public record UserView(
        Long id,
        String username,
        String realName,
        Long collegeId,
        String major,
        String className,
        String phone,
        String email,
        String userType,
        Integer status,
        LocalDateTime createTime
) {
    public static UserView from(CompUser user) {
        return new UserView(
                user.getId(),
                user.getUsername(),
                user.getRealName(),
                user.getCollegeId(),
                user.getMajor(),
                user.getClassName(),
                user.getPhone(),
                user.getEmail(),
                user.getUserType(),
                user.getStatus(),
                user.getCreateTime()
        );
    }
}
