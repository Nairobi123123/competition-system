package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("comp_reminder_record")
public class CompReminderRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String reminderType;
    private Long bizId;
    private Long userId;
    private LocalDate remindDate;
    private String status;
    private String message;
    private LocalDateTime createTime;
}
