package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("comp_review_task")
public class CompReviewTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private Long expertId;
    private Long teamId;
    private String status;
    private BigDecimal score;
    private String comment;
    private LocalDateTime createTime;
    private LocalDateTime submitTime;
}
