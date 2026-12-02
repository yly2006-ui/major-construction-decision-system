package com.ruoyi.sztb.imp.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.create.DqTicketDispatch;
import com.ruoyi.sztb.imp.domain.query.DqTicketQuery;
import com.ruoyi.sztb.imp.domain.update.DqTicketClose;
import com.ruoyi.sztb.imp.domain.vo.DqTicketImportBatchVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketStatsVo;
import com.ruoyi.sztb.imp.domain.vo.DqTicketVo;

/**
 * 脏数据工单服务（模块 03 / T03-4、BR-DQ-03）
 *
 * 工单是「导入失败行」的流转载体：教务处派单（定责任人与时限）→ 责任人开始处理 → 闭环。
 * 一条失败行最多挂一张工单，一张工单挂一组同 (专业, 命中规则) 的失败行。
 *
 * <b>工单不改数据</b>：闭环只登记「办完了」，不把数据补进 imp_row_data。
 * 要补数据仍是「驳回原批次 + 重传」那条路（imp_batch 侧的口径）。
 *
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDqTicketService
{
    /**
     * 查询工单列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回行的 majorName / ownerName / rowCount 已由本层回填完成。
     *
     * @param query 查询条件（编号/部门模糊，批次/专业/规则/责任人/状态/优先级精确，可只看超时）
     * @return 当前页数据与总数
     */
    TableDataInfo<DqTicketVo> pageQuery(DqTicketQuery query);

    /**
     * 按ID查询工单详情
     *
     * @param ticketId 工单ID
     * @return 工单视图对象
     */
    R<DqTicketVo> detail(Long ticketId);

    /**
     * 派单：把一批未生成工单的失败行按 (专业, 命中规则) 分组，每组生成一张工单
     *
     * 分组是刻意的 —— 一份 Excel 失败几百行时，逐行建单会让工单列表被同一类问题淹没；
     * 按「专业 + 规则」归并后，每张工单对应一个可指派、可闭环的具体问题。
     *
     * 全过程在同一事务内：任一组的失败行已被并发派单占用，整笔回滚（不留半批工单）。
     * 成功后回填 imp_error_row.ticket_id —— 这是「失败行是否已生成工单」筛选的依据。
     *
     * @param create 派单参数（批次必填；可限定命中规则或精确指定失败行）
     * @return 本次生成的工单列表；无行可派时返回失败提示
     */
    R<List<DqTicketVo>> dispatch(DqTicketDispatch create);

    /**
     * 开始处理：open → processing
     *
     * 仅待处理（open）可开始；已升级（escalated）的工单不再回到处理中，
     * 升级只是提醒上级、不阻断办理，办完直接闭环。
     *
     * @param ticketId 工单ID
     * @return 操作结果
     */
    R<?> start(Long ticketId);

    /**
     * 闭环：open / processing / escalated → closed
     *
     * 写闭环时间与佐证。**不校验「数据是否真的补进来了」** ——
     * 工单闭环是流程留痕，数据修正走 imp_batch 的驳回重传。
     *
     * @param ticketId 工单ID
     * @param close 闭环参数（佐证附件可选、办理说明可选）
     * @return 操作结果
     */
    R<?> close(Long ticketId, DqTicketClose close);

    /**
     * 升级：超时未闭环的工单提醒上级（escalate_level 置 1）
     *
     * 1.0 没有定时任务驱动 SLA，升级是**人工动作**：超时清单里看得到（overdueFlag=1），
     * 由教务处点升级留下痕。未超时的工单不允许升级，避免升级失去含义。
     *
     * @param ticketId 工单ID
     * @return 操作结果
     */
    R<?> escalate(Long ticketId);

    /**
     * 工单统计（BR-DQ-03「闭环率进驾驶舱」）
     *
     * 出总数、四个状态分项、超时未闭环数与闭环率。驾驶舱（模块 07，B 线）要接这张卡时
     * 读本接口即可 —— 与 IEvalVerdictService 读 imp_row_data 是同一个方向。
     *
     * @param importId 来源导入批次ID，可空（空=全量）
     * @param ownerUserId 责任人用户ID，可空（空=全量）
     * @return 统计数据
     */
    R<DqTicketStatsVo> stats(Long importId, Long ownerUserId);

    /**
     * 工单列表页「导入批次」筛选框的下拉数据源
     *
     * <b>只出当前用户可见范围内确实有工单的导入批次</b>，收窄口径与列表 / 统计完全一致
     * （见 {@code ImpPermissionSupport#applyTicketScope}）：学院管理员＝本院专业下
     * 或责任人是他自己的，专业负责人＝本专业或自己名下，教务处 / 校领导 / 超管不限。
     *
     * 与 {@code IImpBatchService#pageQuery}（全量批次）的区别见 {@code DqTicketImportBatchVo}
     * 的类注释：那个含「一条失败行都没有」的批次，派单弹窗要靠它，两者用途不同不可互换。
     *
     * @return 批次下拉选项，按导入批次倒序（最近上传的排最前）；无可见工单时返回空列表
     */
    List<DqTicketImportBatchVo> importBatchOptions();
}
