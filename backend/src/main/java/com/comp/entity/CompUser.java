package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_user")
public class CompUser {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;
    private String realName;
    private Long collegeId;
    private Long majorId;
    private String major;
    private String grade;
    private String className;
    private String phone;
    private String email;
    private String userType;
    private Integer status;
    private Integer tokenVersion;
    private Integer mustChangePassword;
    private LocalDateTime createTime;
}
