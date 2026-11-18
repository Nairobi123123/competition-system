package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompReviewTask;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompReviewTaskMapper extends BaseMapper<CompReviewTask> {
    @Select("SELECT * FROM comp_review_task WHERE id = #{id} FOR UPDATE")
    CompReviewTask selectByIdForUpdate(@Param("id") Long id);
}
