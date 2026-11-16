package com.comp.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("comp_team_member")
public class CompTeamMember {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long teamId;
    private Long editionId;
    private Long userId;
    private String roleInTeam;
    private String status;
    private Long inviteBy;
    private Long memberRank;
    private BigDecimal creditRatio;
    private LocalDateTime inviteTime;
    private LocalDateTime respondTime;
    private LocalDateTime joinTime;
}
