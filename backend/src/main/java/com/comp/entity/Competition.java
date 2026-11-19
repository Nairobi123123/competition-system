package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("competition")
public class Competition {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String category;
    private String level;
    private String organizer;
    private String description;
    private String rules;
    private String attachmentName;
    private String attachmentPath;
    private String status;
    private Long createBy;
    private LocalDateTime createTime;
}
