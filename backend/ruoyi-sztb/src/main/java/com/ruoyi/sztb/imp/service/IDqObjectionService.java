package com.ruoyi.sztb.imp.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.create.DqObjectionCreate;
import com.ruoyi.sztb.imp.domain.query.DqObjectionQuery;
import com.ruoyi.sztb.imp.domain.update.DqObjectionReply;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionIndicatorOptionVo;
import com.ruoyi.sztb.imp.domain.vo.DqObjectionVo;

/**
 * 口径异议服务（模块 03 / T03-5、BR-DQ-05）
 *
 * 专业发起 → 教务处核复（5 个工作日）→ 留痕。
 *
 * <b>异议不改动已定格快照</b>（BR-DQ-05 原文）：核复只登记结论，
 * 本服务**没有任何写 imp_row_data / 快照数据的代码路径**。
 * 采纳之后的重算由教务处按流程人工推进（数据侧修正走 imp_batch 的「驳回 + 重传」）。
 *
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDqObjectionService
{
    /**
     * 查询口径异议列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回行的 majorName / applyUserName / replyUserName / overdueFlag 已由本层回填完成。
     *
     * @param query 查询条件（批次/专业/册子/指标/发起人/状态精确，可只看超时未核复）
     * @return 当前页数据与总数
     */
    TableDataInfo<DqObjectionVo> pageQuery(DqObjectionQuery query);

    /**
     * 按ID查询异议详情
     *
     * @param objectionId 异议ID
     * @return 异议视图对象
     */
    R<DqObjectionVo> detail(Long objectionId);

    /**
     * 发起异议「指标编码」字段的下拉数据源
     *
     * 返回 dim_indicator 全部未删除指标，label=指标名、value=indicator_code、
     * groupName=归属图中文名（招生图/就业图置顶）。与发起校验口径一致（只过滤 del_flag，
     * 不过滤 status），保证「下拉能选到的，提交必能通过存在性校验」。
     *
     * @return 指标下拉选项（已按分组顺序排好，前端可直接按 groupName 分组渲染）
     */
    List<DqObjectionIndicatorOptionVo> indicatorOptions();

    /**
     * 发起异议（专业提报，状态置 pending）
     *
     * 发起人与发起时间由服务端取当前登录用户与当前时刻；核复时限按
     * 参数 slaHours.objectionReplyWorkdays 个工作日推算（跳过周六周日，默认 5）。
     *
     * 同一（批次, 专业, 指标）只允许存在一条待核复的异议：待核复期间重复发起会让
     * 5 个工作日的时限与逾期清单失去意义，先等核复结论、确有新证据再提。
     *
     * @param create 发起参数
     * @return 新增的异议视图对象
     */
    R<DqObjectionVo> create(DqObjectionCreate create);

    /**
     * 核复异议（教务处出结论：采纳 / 不采纳）
     *
     * 仅 pending 待核复可核复，且核复结论**只能是 accepted / rejected** ——
     * 核复动作的语义就是把待核复结束掉，不接受改回 pending。
     * 核复人、核复时间由服务端取当前登录用户与当前时刻。
     *
     * @param objectionId 异议ID
     * @param reply 核复参数（结论必填、核复说明必填）
     * @return 操作结果
     */
    R<?> reply(Long objectionId, DqObjectionReply reply);
}
