package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("comp_work_version")
public class CompWorkVersion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long teamId;
    private Integer versionNo;
    private String workTitle;
    private String fileName;
    @JsonIgnore
    private String filePath;
    private Long submittedBy;
    private LocalDateTime submittedAt;
    private String status;
}
