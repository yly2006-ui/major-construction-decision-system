package com.ruoyi.sztb.output.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 学年（A 线表 eval_school_year）只读查询（模块 07 清单水印用）
 *
 * <p><b>跨线只读纪律</b>：本表属 A 线。B 线只 SELECT、绝不写；
 * 不建实体、不建增删改方法，避免与 A 线的写入路径打架。
 *
 * @author yly
 */
public interface EvalSchoolYearMapper
{
    /**
     * 取学年编码（如 2026-2027），用于清单水印文案
     *
     * @param yearId 学年ID
     * @return 学年编码，查不到返回 null
     */
    @Select("SELECT year_code FROM eval_school_year WHERE year_id = #{yearId}")
    String selectYearCode(@Param("yearId") Long yearId);
}
