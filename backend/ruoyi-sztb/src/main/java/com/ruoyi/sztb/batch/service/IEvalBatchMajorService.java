package com.ruoyi.sztb.batch.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.batch.domain.create.EvalBatchMajorCreate;
import com.ruoyi.sztb.batch.domain.query.EvalBatchMajorQuery;
import com.ruoyi.sztb.batch.domain.update.EvalBatchMajorUpdate;
import com.ruoyi.sztb.batch.domain.update.EvalBatchPrevCategoryUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchMajorVo;
import com.ruoyi.sztb.batch.domain.vo.EvalBatchScopeGenerateVo;

/**
 * 批次参评专业范围服务（模块 02，T02-5）
 *
 * 本表是填报期的进度分母与台账过滤基数，也是 org_major 删除守卫的依据
 * （专业一旦进过批次参评范围就不允许删除）。
 *
 * 两种落地方式：一是按专业档案的参评标记批量生成（generateScope，幂等），
 * 二是逐条增删改（范围只能在批次筹备期调整）。
 *
 * 不提供删除：表无 del_flag，排除某专业用 in_scope_flag='0'（D5）。
 *
 * 事务约定：create / updateBatchMajor / generateScope / updatePrevCategory 为事务方法，
 * 并写审计日志（IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IEvalBatchMajorService {

    /**
     * 查询批次参评专业范围列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。
     *
     * @param query 查询条件（batchId/yearId/majorId/collegeId/inScopeFlag/prevCategory）
     * @return 当前页数据与总数
     */
    TableDataInfo<EvalBatchMajorVo> pageQuery(EvalBatchMajorQuery query);

    /**
     * 按ID查询范围行详情
     *
     * @param id 自增主键
     * @return 范围行视图对象
     */
    R<EvalBatchMajorVo> detail(Long id);

    /**
     * 新增一条范围行
     *
     * year_id / college_id 由服务层从批次与专业档案冗余带出，不接受前端传入。
     * 批次必须处于筹备期，且 (batchId, majorId) 不能重复。
     *
     * @param create 范围行新增参数
     * @return 操作结果
     */
    R<?> create(EvalBatchMajorCreate create);

    /**
     * 修改范围行（主要是纳入/排除开关）
     *
     * 批次必须处于筹备期；batch_id 与 major_id 不可改动。
     *
     * @param update 范围行更新参数
     * @return 操作结果
     */
    R<?> updateBatchMajor(EvalBatchMajorUpdate update);

    /**
     * 按专业档案批量生成批次参评专业范围
     *
     * 取 org_major 中未删除且 eval_flag=1 的专业，逐条落范围行；
     * 已存在的 (batchId, majorId) 跳过，重复调用不产生重复行。
     * prev_category 留空 —— 1.0 滞回带已砍，由 updatePrevCategory 独立回填。
     *
     * @param batchId 批次ID
     * @return 本次生成条数与批次现有总条数
     */
    R<EvalBatchScopeGenerateVo> generateScope(Long batchId);

    /**
     * 回填上学年五类结论（BR-ACAD-08 结转口子）
     *
     * 1.0 已砍掉滞回带，prev_category 仅预留、无消费方；本接口是独立回填入口，
     * 2.0 启用滞回带时由上游灌入历史结论。按 (batchId, majorId) 逐条定位，有一条对不上即整笔回滚。
     *
     * @param update 回填参数（批次ID + 按专业逐条的结论）
     * @return 操作结果
     */
    R<?> updatePrevCategory(EvalBatchPrevCategoryUpdate update);
}
