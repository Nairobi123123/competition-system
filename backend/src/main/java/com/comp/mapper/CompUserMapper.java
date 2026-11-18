package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompUser;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompUserMapper extends BaseMapper<CompUser> {
    @Select("SELECT * FROM comp_user WHERE id = #{id} FOR UPDATE")
    CompUser selectByIdForUpdate(@Param("id") Long id);
}
