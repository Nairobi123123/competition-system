package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_notice")
public class CompNotice {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private String title;
    private String content;
    private Long publisherId;
    private String status;
    private LocalDateTime createTime;
}
