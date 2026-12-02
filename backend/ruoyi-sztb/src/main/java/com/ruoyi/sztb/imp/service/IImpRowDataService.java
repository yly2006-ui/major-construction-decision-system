package com.ruoyi.sztb.imp.service;

import java.util.List;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.query.ImpRowDataQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpRowDataVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;

/**
 * 导入指标明细服务（模块 03 / T03-3）
 *
 * **只读**：行数据由导入引擎产生，不开放手工增删改。要改数据只能驳回批次后重传，
 * 这与 imp_row_data 没有 del_flag、带 source_row_no 可回溯的设计是一致的。
 *
 * @author ocy
 */
public interface IImpRowDataService
{
    /**
     * 分页查询导入指标明细
     *
     * @param query 查询条件（导入批次 / 专业 / 指标 / 年份 / 维度）
     * @return 分页结果
     */
    TableDataInfo<ImpRowDataVo> pageQuery(ImpRowDataQuery query);

    /**
     * 取某专业在某页面上全部启用指标的趋势序列（招生图 P07 / 就业图 P08 的数据源）
     *
     * <p>为什么需要这个方法：{@link #pageQuery} 的 dataYear 是等值匹配（eq），没有区间查询 ——
     * 而趋势图要的是一个指标近 5 年（招生）或近 3 年（就业）的连续序列，
     * 走分页接口得按年发 5 次请求，且每次都要前端自己把指标元信息拼回去。
     *
     * <p><b>取数口径与 {@link #pageQuery} 完全一致</b>，两处必须同步改：
     * 只取 <b>已入库批次</b>（{@code imp_batch.status = 'stored'}）的行。在途批次的行在
     * upload 阶段就已写进 imp_row_data，被驳回批次的行也留在表里（本表无 del_flag），
     * 拿它们画图等于让图说谎。
     *
     * <p>窗口末年（anchor）取该专业在此页面上**实际有数据的最大年份**，而不是当前自然年 ——
     * 今年还没导入时，按自然年取会让整张图空白，看起来像"专业没数据"，
     * 实际是"数据还没来"。调用方也可显式传入 endYear 覆盖。
     *
     * <p>返回的每个指标窗口宽度取它自己的 {@code trend_years}，窗口外的年份不返回。
     *
     * @param majorId  专业ID
     * @param pageCode 页面编码（P07 招生图 / P08 就业图），取 dim_indicator.page_code
     * @param endYear  窗口末年；传 null 表示按数据自身的最大年份自动定
     * @return 指标趋势序列列表，按指标ID升序；该页面无启用指标或专业无数据时，返回空列表
     */
    List<ImpTrendVo> trendSeries(Long majorId, String pageCode, Integer endYear);

    /**
     * 批量取多个专业在同一页面上的指标趋势序列（{@link #trendSeries} 的多专业版本）
     *
     * <p>为什么需要批量版：专业列表页要给每个专业带上招生计划完成率（P07），
     * 一页最多 200 个专业，逐个调 {@link #trendSeries} 会产生 2N 次查询（指标 + 行数据各 N 次）；
     * 批量版指标只查一次、行数据一次 IN 查询，窗口裁剪口径与单专业版完全一致。
     *
     * @param majorIds 专业ID集合（空集合直接返回空 Map）
     * @param pageCode 页面编码（P07 招生图 / P08 就业图），取 dim_indicator.page_code
     * @param endYear  窗口末年；传 null 表示按各专业数据自身的最大年份自动定（与单专业版口径一致）
     * @return majorId → 该专业的指标趋势序列；无数据的专业映射为空列表（不是 null，键也保留）
     */
    java.util.Map<Long, List<ImpTrendVo>> trendSeriesBatch(java.util.Collection<Long> majorIds, String pageCode, Integer endYear);
}
