package com.ruoyi.sztb.output.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 能力表自评（A 线表 fill_ability_self）只读查询（模块 07 差异说明任务用）
 *
 * <p><b>跨线只读纪律</b>：本表属 A 线（模块 02 填报）。B 线只 SELECT、绝不写；
 * 不建实体、不建增删改方法，避免与 A 线的写入路径打架。
 *
 * @author yly
 */
public interface FillAbilitySelfMapper
{
    /**
     * 取某册子的五维自评档位
     *
     * @param submissionId 册子ID
     * @return 每行 {dimCode, anchorLevel, scaleVersion}；
     *         scaleVersion 供规则分留痕（BR-DICT-05 量表版本落库）
     */
    @Select("SELECT dim_code AS dimCode, anchor_level AS anchorLevel, scale_version AS scaleVersion "
            + "FROM fill_ability_self WHERE submission_id = #{submissionId}")
    List<Map<String, Object>> selectSelfLevels(@Param("submissionId") Long submissionId);
}
