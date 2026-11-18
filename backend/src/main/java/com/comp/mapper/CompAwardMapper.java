package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompAward;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompAwardMapper extends BaseMapper<CompAward> {
    @Select("SELECT * FROM comp_award WHERE id = #{id} FOR UPDATE")
    CompAward selectByIdForUpdate(@Param("id") Long id);
}
