package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("comp_edition_quota")
public class CompEditionQuota {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private Long collegeId;
    private Integer quota;
}
