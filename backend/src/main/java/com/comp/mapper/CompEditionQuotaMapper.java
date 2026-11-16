package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompEditionQuota;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CompEditionQuotaMapper extends BaseMapper<CompEditionQuota> {
    @Select("SELECT * FROM comp_edition_quota WHERE edition_id = #{editionId} "
            + "AND college_id = #{collegeId} FOR UPDATE")
    CompEditionQuota selectForUpdate(@Param("editionId") Long editionId,
                                    @Param("collegeId") Long collegeId);
}
