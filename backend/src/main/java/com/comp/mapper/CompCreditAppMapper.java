package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompCreditApp;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompCreditAppMapper extends BaseMapper<CompCreditApp> {
    @Select("SELECT * FROM comp_credit_app WHERE id = #{id} FOR UPDATE")
    CompCreditApp selectByIdForUpdate(@Param("id") Long id);
}
