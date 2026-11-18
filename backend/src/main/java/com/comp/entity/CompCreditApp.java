package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("comp_credit_app")
public class CompCreditApp {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long awardId;
    private Long userId;
    private Long teamId;
    private String sourceType;
    private String externalCompetition;
    private String externalAwardLevel;
    private String certificatePath;
    private LocalDate certificateDate;
    private BigDecimal creditApply;
    private String status;
    private Long collegeAuditBy;
    private Long schoolAuditBy;
    private BigDecimal approvedCredit;
    private String auditNote;
    private LocalDateTime statusChangedAt;
    private LocalDateTime createTime;
}
