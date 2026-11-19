package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompCompetitionCategory;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompCompetitionCategoryMapper extends BaseMapper<CompCompetitionCategory> {
    @Select("SELECT * FROM comp_competition_category WHERE id = #{id} FOR UPDATE")
    CompCompetitionCategory selectByIdForUpdate(@Param("id") Long id);
}
