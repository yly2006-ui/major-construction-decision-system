package com.ruoyi.sztb.imp.mapper;

import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.imp.domain.entity.ImpRowData;
import com.ruoyi.sztb.imp.domain.vo.ImpRowKeyVo;
import com.ruoyi.sztb.imp.domain.vo.ImpRowValueVo;
import org.springframework.stereotype.Repository;

/**
 * 导入指标明细 Mapper
 *
 * 本表**没有 del_flag 列**，导入行带 source_row_no 可回溯到源文件行号，是证据链的一部分。
 *
 * 自定义 SQL 见 resources/mapper/imp/ImpRowDataMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface ImpRowDataMapper extends BaseMapper<ImpRowData>
{
    /**
     * 取某学年某数据类型下**已入库**的全部业务键（BR-DQ-02「不覆盖既有数据」的比对基准）
     *
     * 只取 status='stored' 的批次：在途批次（uploaded/validating/diff_confirm）的行
     * 还没定格，不算「既有数据」。
     *
     * <p><b>更正一处老注释（2026-09-29）：</b>原先这里写「驳回的批次根本不写 imp_row_data」，
     * 与代码不符 —— upload 阶段就把通过行写进 imp_row_data 了（那时状态还是 diff_confirm），
     * reject 只把批次状态改成 rejected，**行仍然留在表里**。真正把它们排除在外的是
     * 本查询的 {@code b.status = 'stored'} 条件，不是「没写进去」。
     * 这意味着被驳回批次的残留行会一直占着表，谁也清不掉（本表无 del_flag）——
     * 口径如此，但要清楚库里存在这类行。
     *
     * 一次取回、内存比对，是刻意的：5000 行导入若逐行查库，
     * 非功能需求「导入 5000 行模板校验 &lt; 60s」基本不可能达标。
     *
     * @param yearId 学年ID
     * @param dataType 数据类型
     * @return 业务键列表（majorId / indicatorId / dataYear / dimKey），无数据返回空列表
     */
    List<ImpRowKeyVo> selectStoredKeys(@Param("yearId") Long yearId, @Param("dataType") String dataType);

    /**
     * 取一批 (专业, 指标, 数据年份) 上**已入库**的行值，作为环比突变校验的基准
     *
     * 与 {@link #selectStoredKeys} 的两处口径差别，都是刻意的：
     * <ol>
     *   <li><b>不带 year_id / data_type</b> —— 基准问的是「这个专业这个指标上一年是多少」，
     *       而 data_year 是绝对年份，上一期数据不管挂在哪一学年、哪个数据类型下导入的，
     *       都仍是上一期。按学年过滤反而会让跨学年的基准取不到。</li>
     *   <li><b>带 value_num</b> —— 环比要比的是值，不是键。</li>
     * </ol>
     * 仍然只取 status='stored'：在途批次的行（upload 阶段就已写入 imp_row_data）
     * 还没定格，被驳回批次的行也在表里，拿它们当基准会让提醒忽真忽假。
     *
     * @param majorIds 专业ID集合，调用方保证非空
     * @param indicatorIds 指标ID集合，调用方保证非空
     * @param dataYears 上一期数据年份集合，调用方保证非空
     * @return 基准值列表，无数据返回空列表
     */
    List<ImpRowValueVo> selectStoredValues(@Param("majorIds") Collection<Long> majorIds,
            @Param("indicatorIds") Collection<Long> indicatorIds,
            @Param("dataYears") Collection<Integer> dataYears);
}
