package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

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
    @TableField(exist = false)
    private List<Long> targetCollegeIds;
    @TableField(exist = false)
    private List<String> targetMajors;
    @TableField(exist = false)
    private List<String> targetGrades;
}
