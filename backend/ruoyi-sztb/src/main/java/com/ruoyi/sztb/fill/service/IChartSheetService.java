package com.ruoyi.sztb.fill.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.fill.domain.create.ChartSheetSaveDto;
import com.ruoyi.sztb.fill.domain.vo.ChartSheetVo;

/**
 * 产业图 / 岗位图表格填报服务（模块 04 · 2026-11-01 甲方需求）
 *
 * <p>三个方法的职责边界：
 * <ul>
 *   <li>{@link #get} —— 填报端打开表，未填过也返回空壳（version=0）；</li>
 *   <li>{@link #save} —— 整表保存，带乐观锁与内容摘要短路；写操作第一行是编辑守卫；</li>
 *   <li>{@link #view} —— 只读查看，给学院管理员、校领导、评审专家用，不做编辑守卫。</li>
 * </ul>
 *
 * <p><b>本服务不写老表、不改四图</b>：{@code fill_industry_map} / {@code fill_post_map}
 * 一行不动，四图渲染与统计仍走 {@code ChartService}。表格数据是否并入统计是下一轮的议题，
 * 现在保持两套数据互不干扰，才能随时回退。
 *
 * @author ocy
 */
public interface IChartSheetService
{
    /**
     * 打开表格（填报端）
     *
     * @param submissionId 册子ID
     * @param sheetType    表格类型：industry / post
     * @return 表格视图；未填过时返回空壳（sheetId=null、version=0、payloadJson=null）；不可见时抛业务异常
     */
    ChartSheetVo get(Long submissionId, String sheetType);

    /**
     * 整表保存
     *
     * @param dto 入参（整张表 + 版本号）
     * @return 保存后的完整行（含新版本号与新行数），前端据此原地更新，不必整表重拉
     */
    R<ChartSheetVo> save(ChartSheetSaveDto dto);

    /**
     * 只读查看（院长 / 校领导 / 专家）
     *
     * @param submissionId 册子ID
     * @param sheetType    表格类型：industry / post
     * @return 表格视图，语义同 {@link #get}
     */
    ChartSheetVo view(Long submissionId, String sheetType);
}
