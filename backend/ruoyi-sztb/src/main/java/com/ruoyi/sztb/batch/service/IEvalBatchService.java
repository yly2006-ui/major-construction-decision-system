package com.ruoyi.sztb.batch.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.batch.domain.create.EvalBatchCreate;
import com.ruoyi.sztb.batch.domain.create.EvalBatchStageApplyCreate;
import com.ruoyi.sztb.batch.domain.query.EvalBatchQuery;
import com.ruoyi.sztb.batch.domain.query.EvalBatchStageLogQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageApplyBatchAudit;
import com.ruoyi.sztb.batch.domain.update.EvalBatchStageChange;
import com.ruoyi.sztb.batch.domain.update.EvalBatchUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageApplyVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchStageLogVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchVo;

/**
 * 评审批次服务（模块 02，T02-2、T02-3、T02-4）
 *
 * 七阶段状态机（BR-ACAD-04）：prepare→filling→snapshot→reviewing→verdict→list_lock→archived，
 * 只能顺推且不能跳级；逆向迁移需二级审批人 + 迁移理由，并写入 eval_batch_stage_log 留痕。
 * 批次出生即 prepare 阶段，之后只能通过 changeStage 迁移。
 *
 * 不提供删除：20 张下游表挂 batch_id，批次只能推进到 archived（表也无 del_flag）。
 *
 * 事务约定：create / updateBatch / changeStage 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IEvalBatchService {

    /**
     * 查询批次列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。
     *
     * @param query 查询条件（batchCode/batchName 模糊，yearId/batchType/stage 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<EvalBatchVo> pageQuery(EvalBatchQuery query);

    /**
     * 按ID查询批次详情
     *
     * @param batchId 批次ID
     * @return 批次视图对象
     */
    R<EvalBatchVo> detail(Long batchId);

    /**
     * 新增批次
     *
     * 批次号唯一；学年必须已存在；出生即 prepare 阶段，stage 不接受前端传入。
     * 同学年同类型已有进行中批次时拒绝（BR-ACAD-03）。
     *
     * @param create 批次新增参数
     * @return 操作结果
     */
    R<?> create(EvalBatchCreate create);

    /**
     * 修改批次基础信息
     *
     * stage 不通过本方法改动，走 changeStage。
     *
     * @param update 批次更新参数
     * @return 操作结果
     */
    R<?> updateBatch(EvalBatchUpdate update);

    /**
     * 批次阶段顺向迁移（BR-ACAD-04）
     *
     * 只承接顺向：目标阶段必须是当前阶段的下一阶段（不能跳级），迁移即时生效并留痕。
     * 逆向迁移不再走本接口，改走 {@link #applyStageReverse} → {@link #auditStageApply} 审批流。
     *
     * @param batchId 批次ID
     * @param change 迁移参数（目标阶段、理由）
     * @return 操作结果
     */
    R<?> changeStage(Long batchId, EvalBatchStageChange change);

    /**
     * 提交批次阶段逆向迁移申请（BR-ACAD-04 审批流制）
     *
     * 校验逆向 + 二级审批人可用 + 理由必填，生成一条 status=pending 的申请单，
     * 批次阶段暂不改变。审批通过后才真正执行阶段迁移（见 {@link #auditStageApply}）。
     *
     * @param batchId 批次ID
     * @param create 申请参数（目标阶段、理由、二级审批人）
     * @return 操作结果
     */
    R<?> applyStageReverse(Long batchId, EvalBatchStageApplyCreate create);

    /**
     * 审批批次阶段逆向迁移申请（BR-ACAD-04 审批流制）
     *
     * 仅指定审批人（approve_user_id == 当前登录用户）且 status=pending 可操作。
     * 通过 → 真正执行阶段迁移并写留痕/审计；驳回 → 阶段不变，记驳回理由。幂等：已审不可重复审。
     *
     * @param applyId 申请单ID
     * @param audit 审批参数（通过/驳回、意见）
     * @return 操作结果
     */
    R<?> auditStageApply(Long applyId, EvalBatchStageApplyAudit audit);

    /**
     * 批量审批逆向迁移申请（BR-ACAD-04 审批流制）
     *
     * 逐单独立事务、允许部分成功：每单复用 {@link #auditStageApply} 的全套校验
     * （仅指定审批人 / pending 幂等 / 申请人不能自审），某单失败不影响其余单据。
     *
     * @param batchAudit 批量审批参数（明细列表，单批最多 {@code EvalBatchStageApplyBatchAudit.MAX_BATCH_SIZE} 条）
     * @return 逐单结果明细（applyId / success / message）与成功失败计数
     */
    R<?> auditStageApplyBatch(EvalBatchStageApplyBatchAudit batchAudit);

    /**
     * 查询当前登录用户待审批的逆向迁移申请列表（BR-ACAD-04 审批流制）
     *
     * 返回 approve_user_id == 当前登录用户 且 status=pending 的申请单，
     * 带批次号、学年名、申请人/审批人姓名等回填字段。
     *
     * @return 待办申请单列表
     */
    TableDataInfo<EvalBatchStageApplyVo> stageApplyTodo();

    /**
     * 查询批次阶段迁移留痕列表
     *
     * 分页由调用方控制（同 pageQuery）。
     *
     * @param query 查询条件（batchId/fromStage/toStage/forwardFlag）
     * @return 当前页数据与总数
     */
    TableDataInfo<EvalBatchStageLogVo> stageLogPage(EvalBatchStageLogQuery query);
}
