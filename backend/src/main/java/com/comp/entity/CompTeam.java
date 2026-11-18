package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_team")
public class CompTeam {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private Long ruleVersionId;
    private String teamName;
    private Long leaderId;
    private Long collegeId;
    private String status;
    private String rejectReason;
    private Long teacherId;
    private Integer teacherConfirm;
    private LocalDateTime statusChangedAt;
    private LocalDateTime createTime;
}
