package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_college")
public class CompCollege {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String shortName;
    private String dean;
    private Integer enabled;
    private LocalDateTime createTime;
}
