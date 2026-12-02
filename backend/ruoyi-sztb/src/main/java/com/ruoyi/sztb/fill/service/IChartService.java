package com.ruoyi.sztb.fill.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.sztb.fill.domain.vo.ChartVo;

/**
 * 四图渲染服务（甲方 2026-09-29 需求）
 *
 * <p>把分散在两张来源里的数据拼成"能直接画"的形状：
 * 产业图/岗位图来自本册子的填报内容（A 线模块 04），招生图/就业图来自导入的指标数据
 * （A 线模块 03）。后端只出数据，不生成 ECharts option，也不出图片 ——
 * 与仓库既有的「后端出扁平行数据、前端拼渲染」边界一致（1.0 不做白皮书/PDF）。
 *
 * @author ocy
 */
public interface IChartService
{
    /** 图类型：产业图 */
    String TYPE_INDUSTRY = "industry";

    /** 图类型：岗位图 */
    String TYPE_POST = "post";

    /** 图类型：招生图 */
    String TYPE_ENROLL = "enroll";

    /** 图类型：就业图 */
    String TYPE_EMPLOY = "employ";

    /**
     * 渲染四张图（或其中指定的几张）
     *
     * <p>行级权限与 {@code /detail}、{@code /check}、{@code /package} 共用同一套
     * {@code FillPermissionSupport.visibleError} —— 图里含岗位样本企业、课程与能力点，
     * 这些是册子正文的一部分，换个 submissionId 就能读到别专业的图，必须复核归属。
     *
     * @param submissionId 册子ID
     * @param type         图类型，逗号分隔（industry,post,enroll,employ）；传空表示四张全要
     * @return 渲染载荷；册子不存在、无权查看、或 type 取值非法时返回失败
     */
    R<ChartVo> render(Long submissionId, String type);
}
