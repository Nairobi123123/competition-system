package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompTeam;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompTeamMapper extends BaseMapper<CompTeam> {
    @Select("SELECT * FROM comp_team WHERE id = #{id} FOR UPDATE")
    CompTeam selectByIdForUpdate(@Param("id") Long id);
}
