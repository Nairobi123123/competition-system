package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompTeam;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface CompTeamMapper extends BaseMapper<CompTeam> {
    @Select("SELECT * FROM comp_team WHERE id = #{id} FOR UPDATE")
    CompTeam selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT * FROM comp_team WHERE edition_id = #{editionId} "
            + "AND college_id = #{collegeId} "
            + "AND status IN ('APPROVED', 'RECOMMENDED') FOR UPDATE")
    List<CompTeam> selectQuotaOccupyingForUpdate(@Param("editionId") Long editionId,
                                                @Param("collegeId") Long collegeId);
}
