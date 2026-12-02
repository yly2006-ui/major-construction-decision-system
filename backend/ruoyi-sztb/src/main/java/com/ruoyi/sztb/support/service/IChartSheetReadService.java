package com.ruoyi.sztb.support.service;

import java.util.List;
import java.util.Map;
import com.ruoyi.sztb.support.domain.vo.ChartFileRefVo;
import com.ruoyi.sztb.support.domain.vo.ChartSheetBlockVo;

/**
 * 产业图 / 岗位图表格填报的只读读取服务（B 线跨模块使用）
 *
 * <p><b>只读、不写、不做权限判断</b>：权限由调用方（专家材料、快照、清单）自己守。
 * 本服务只负责把 A 线 {@code fill_chart_sheet} 的整表 JSON 安全地取出来，
 * 解析失败也只记 warning，绝不因为一行坏 JSON 让评审/快照整条链路 500。
 *
 * <p><b>为什么放在 support 而不是 fill</b>：A 线的表由 A 线写，B 线只在 05/06/07
 * 三处读；放 support（横切模块）避免 B 线各模块各自 new 一个 Mapper、各自解析一份 JSON。
 *
 * @author yly
 */
public interface IChartSheetReadService
{
    /**
     * 读取一个册子的两张表
     *
     * @param submissionId 册子ID
     * @return 固定包含 industry / post 两个键；没填过的类型返回 present=false 的空块
     */
    Map<String, ChartSheetBlockVo> load(Long submissionId);

    /**
     * 读取单张表
     *
     * @param submissionId 册子ID
     * @param sheetType    industry / post
     * @return 只读块；没填过时 present=false
     */
    ChartSheetBlockVo loadOne(Long submissionId, String sheetType);

    /**
     * 从快照 payload 里还原冻结时的表格块
     *
     * <p>用于「评审看定格」：快照里有 {@code chartSheets} 时优先读快照，
     * 老快照（v1，没有该键）返回 null，由调用方回落实时数据。
     *
     * @param payloadJson 快照整包 JSON
     * @return 表格块；老快照 / 解析失败返回 null
     */
    Map<String, ChartSheetBlockVo> loadFromSnapshotPayload(String payloadJson);

    /**
     * 是否至少有一张表有数据
     *
     * @param blocks 表格块
     * @return 任一 present=true 返回 true
     */
    boolean anyPresent(Map<String, ChartSheetBlockVo> blocks);

    /**
     * 收集表格单元格里挂的附件引用（快照留痕 / 评审佐证展示用）
     *
     * @param blocks 表格块
     * @return 按 fileId 去重后的附件引用；无附件返回空列表
     */
    List<ChartFileRefVo> collectFileRefs(Map<String, ChartSheetBlockVo> blocks);

    /**
     * 产业图里的产业链名称（清单「方向初稿」兜底用）
     *
     * @param submissionId 册子ID
     * @return 去重后的链名；没填过返回空列表
     */
    List<String> industryChainNames(Long submissionId);

    /**
     * 产业图「典型企业」列里的企业名称（COI 预检兜底用）
     *
     * @param submissionId 册子ID
     * @return 去重后的企业名；没填过返回空列表
     */
    List<String> industryEnterpriseNames(Long submissionId);
}
