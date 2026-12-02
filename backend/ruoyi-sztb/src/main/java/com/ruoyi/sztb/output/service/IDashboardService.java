package com.ruoyi.sztb.output.service;

import com.ruoyi.sztb.output.domain.vo.CurrentBatchVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownMetaVo;
import com.ruoyi.sztb.output.domain.vo.DashboardDrilldownVo;
import com.ruoyi.sztb.output.domain.vo.DashboardKpiVo;
import com.ruoyi.sztb.output.domain.vo.ListSummaryVo;
import com.ruoyi.sztb.output.domain.vo.ReviewProgressVo;
import java.util.List;

/**
 * 决策驾驶舱服务（模块 07 · T07-10）
 *
 * <p>纯只读统计，不写任何数据、不写审计。
 *
 * <p>驾驶舱的交付范围是四张 KPI 卡，加上批次状态卡（批次阶段状态机）。
 * 设计稿里的「红线预扫描」不在范围内，因此 KPI 的 {@code notInScope} 中列有 {@code redLineWarnCount}。
 *
 * <p>各方法均接收可选 {@code yearId}：传值则统计收敛到该学年，
 * 传 {@code null} 则统计全库所有学年。学年是 A 线模块 02 维护的全局时间轴
 * （{@code eval_school_year.is_current}），但与专业主数据无关。
 *
 * @author yly
 */
public interface IDashboardService
{
    /**
     * KPI 卡：在招专业数与填报进度 + 行动任务概览
     *
     * <p>「红线预警专业数」「SLA 达成率」当前无数据源，由返回体的 {@code notInScope} 显式标注。
     *
     * <p>注意「在招专业数」**不受 yearId 影响**（专业是主数据，与学年无对应关系），
     * 其余填报/任务类指标随 yearId 收敛。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return KPI 卡
     */
    DashboardKpiVo selectKpis(Long yearId);

    /**
     * 三清单摘要（类型 / 状态 / 条目数 / 版本）
     *
     * @param yearId 学年ID，可空；为空时返回全部学年（按学年倒序）
     * @return 清单摘要列表
     */
    List<ListSummaryVo> selectListSummaries(Long yearId);

    /**
     * 评审进度摘要（总数 / 已评 / 未评 / COI 三态 + 主动申报回避 + 锁定来源拆分）
     *
     * <p>**互斥四段**（前端进度环可直接用，加和恒等于 total）：
     * {@code scored + pending + coiLockedConflict + coiLockedAvoid = total}。
     * blocked 与（blocked = coiLockedConflict + coiLockedAvoid）继续下发，老消费方不受影响。
     *
     * @param yearId 学年ID，可空；为空时不限学年
     * @return 评审进度
     */
    ReviewProgressVo selectReviewProgress(Long yearId);

    /**
     * 当前批次状态（批次名 / 阶段 / 阶段进度 / 剩余天数）
     *
     * <p>支撑驾驶舱 P02「当前批次状态」卡（阶段步进条 + 剩余天数 + 百分比）。
     * 数据取自 A 线 {@code eval_batch}，**只读**；「当前」的判定口径见
     * {@link com.ruoyi.sztb.output.mapper.DashboardMapper#selectCurrentBatch(Long)}。
     *
     * <p>**无候选批次时返回全空字段的对象（非 null）**，前端据 batchId 是否为 null 判断「暂无批次」，
     * 避免前端多写一层判空。
     *
     * @param yearId 学年ID，可空；为空时优先取当前学年的批次
     * @return 当前批次状态
     */
    CurrentBatchVo selectCurrentBatch(Long yearId);

    /**
     * 下钻明细（模块 07 · T07-11 · 2026-10-25 新增）
     *
     * <p>支撑甲方反馈「驾驶舱各模块点击后无反应、无法查看明细」：把每个卡片/分段背后的
     * 明细行原样吐出来，<b>与卡片数字同源同口径</b>（同一张表、同一套 WHERE），
     * 因此「卡片写 11、点进去 11 行」是可自校验的。
     *
     * <p>不做分页：学年过滤后单模块最多数千行，一次取全便于前端「先看全貌再筛选」，
     * 也避免分页接口与卡片数字（总数）之间再引入一层口径差。
     *
     * @param module 模块标识，取值见 {@link #selectDrilldownMetas()}
     * @param yearId 学年ID，可空；为空时不限学年（与 KPI 接口的 yearId 语义一致）
     * @return 明细（含列定义，前端可通用渲染）
     * @throws com.ruoyi.common.exception.ServiceException 模块标识非法时
     */
    DashboardDrilldownVo selectDrilldown(String module, Long yearId);

    /**
     * 下钻元数据清单：驾驶舱有哪些模块可下钻、点下去看什么、怎么跳
     *
     * <p>把这层映射交给后端下发，前端只需维护「卡片 key → module」一张表，
     * 新增下钻点时不必改前端代码。
     *
     * @return 10 个下钻点的元数据（顺序即页面建议顺序）
     */
    List<DashboardDrilldownMetaVo> selectDrilldownMetas();

    /**
     * 下钻明细导出 Excel
     *
     * <p>回应甲方「仅支持三张清单导出」：除三张清单外，驾驶舱每个模块的明细也应能导出，
     * 否则校领导看到「未填报 2 份」却拿不到那 2 行是谁。
     *
     * <p>导出内容与 {@link #selectDrilldown} 完全一致（同一个查询），字典列在写单元格时
     * 翻译成中文，保证人工看表不需要对照编码。
     *
     * @param module 模块标识
     * @param yearId 学年ID，可空
     * @return xlsx 字节流
     */
    byte[] exportDrilldownExcel(String module, Long yearId);
}
