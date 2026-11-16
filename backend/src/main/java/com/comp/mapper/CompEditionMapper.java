package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompEdition;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompEditionMapper extends BaseMapper<CompEdition> {
    @Select("SELECT * FROM comp_edition WHERE id = #{id} FOR UPDATE")
    CompEdition selectByIdForUpdate(@Param("id") Long id);
}
