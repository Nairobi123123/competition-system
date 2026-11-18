package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("comp_award")
public class CompAward {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long editionId;
    private Long teamId;
    private String awardLevel;
    private String awardRank;
    private String certificatePath;
    private String status;
    private Long collegeAuditBy;
    private Long schoolAuditBy;
    private String auditNote;
    private LocalDateTime statusChangedAt;
    private LocalDateTime createTime;
}
