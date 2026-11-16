package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_edition")
public class CompEdition {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long competitionId;
    private String year;
    private String editionName;
    private java.math.BigDecimal budget;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime registerStart;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime registerEnd;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime workEnd;
    private Integer minTeamSize;
    private Integer maxTeamSize;
    private Integer isTeam;
    private Integer reviewExpertCount;
    private Integer crossCollegeAllowed;
    private Integer maxCompetitionsPerStudent;
    private String status;
    private LocalDateTime createTime;
}
