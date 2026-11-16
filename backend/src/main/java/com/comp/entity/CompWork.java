package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_work")
public class CompWork {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long teamId;
    private String workTitle;
    @JsonIgnore
    private String filePath;
    private String fileName;
    private LocalDateTime submitTime;
    private Integer version;
}
