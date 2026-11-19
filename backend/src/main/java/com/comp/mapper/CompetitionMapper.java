package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.Competition;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface CompetitionMapper extends BaseMapper<Competition> {
    @Update("UPDATE competition SET category = #{newName} WHERE category = #{oldName}")
    int updateCategoryName(@Param("oldName") String oldName, @Param("newName") String newName);
}
