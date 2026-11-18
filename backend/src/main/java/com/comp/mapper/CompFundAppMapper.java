package com.comp.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.comp.entity.CompFundApp;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CompFundAppMapper extends BaseMapper<CompFundApp> {
    @Select("SELECT * FROM comp_fund_app WHERE id = #{id} FOR UPDATE")
    CompFundApp selectByIdForUpdate(@Param("id") Long id);

    @Select("SELECT f.* FROM comp_fund_app f "
            + "JOIN comp_team t ON t.id = f.team_id "
            + "WHERE t.edition_id = #{editionId} "
            + "AND f.status IN ('APPROVED', 'PAID') FOR UPDATE")
    List<CompFundApp> selectBudgetOccupyingForEditionForUpdate(
            @Param("editionId") Long editionId);
}
