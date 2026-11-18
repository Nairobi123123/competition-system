package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("comp_notice_target")
public class CompNoticeTarget {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long noticeId;
    private String targetType;
    private String targetValue;
}
