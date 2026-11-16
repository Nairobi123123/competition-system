package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("comp_edition_scope")
public class CompEditionScope {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private String scopeType;
    private String scopeValue;
}
