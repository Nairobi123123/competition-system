package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;

@Data
@TableName("comp_credit_rule")
public class CompCreditRule {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String awardLevel;
    private BigDecimal creditValue;
    private String remark;
}
