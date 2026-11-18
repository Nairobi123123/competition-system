package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("comp_system_config")
public class CompSystemConfig {
    @TableId(type = IdType.INPUT)
    private String configKey;
    private String configValue;
    private LocalDateTime updateTime;
}
