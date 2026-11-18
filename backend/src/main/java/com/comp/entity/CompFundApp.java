package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("comp_fund_app")
public class CompFundApp {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long teamId;
    private String teamName;
    private Long applicantId;
    private String fundType;
    private BigDecimal amount;
    private String description;
    private String invoicePath;
    private String status;
    private String auditNote;
    private LocalDateTime createTime;
    private String bankName;
    private String bankAccount;
    private LocalDateTime paidAt;
    private Long paidBy;
    private String paymentNote;
    private LocalDateTime statusChangedAt;
    @TableField(exist = false)
    private String applicantName;
}
