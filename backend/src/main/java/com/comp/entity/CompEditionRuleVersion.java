package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("comp_edition_rule_version")
public class CompEditionRuleVersion {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private Integer versionNo;
    private Integer active;
    private String ruleJson;
    private Long createdBy;
    private LocalDateTime createTime;
}
