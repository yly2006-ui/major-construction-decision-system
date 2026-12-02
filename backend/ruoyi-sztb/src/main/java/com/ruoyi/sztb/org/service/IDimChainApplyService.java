package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimChainApplyCreate;
import com.ruoyi.sztb.org.domain.query.DimChainApplyQuery;
import com.ruoyi.sztb.org.domain.update.DimChainApplyUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainApplyVo;

/**
 * 产业链新增申请单服务（模块 01，T01-3、BR-CHAIN-03）
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 审批通过后在同一事务内落地：生成 dim_industry_chain 一行 + dim_chain_link 环节行，
 * 并回填 created_chain_id。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimChainApplyService {

    /**
     * 查询申请单列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（chainName 模糊，applyStatus/applyMajorId 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimChainApplyVo> pageQuery(DimChainApplyQuery query);

    /**
     * 按ID查询申请单详情
     *
     * @param applyId 申请单ID
     * @return 申请单视图对象
     */
    R<DimChainApplyVo> detail(Long applyId);

    /**
     * 新增申请单（专业提报，状态置 pending）
     *
     * @param create 申请单新增参数
     * @return 操作结果
     */
    R<?> create(DimChainApplyCreate create);

    /**
     * 修改申请单（仅 pending 待审状态可修改）
     *
     * 审批相关字段（applyStatus/auditUserId/auditTime/auditReason/createdChainId）不可通过本接口改动。
     *
     * @param update 申请单更新参数
     * @return 操作结果
     */
    R<?> updateChainApply(DimChainApplyUpdate update);

    /**
     * 删除申请单（逻辑删除 del_flag=2，仅 pending 待审状态可删）
     *
     * 审计留痕；已删除的申请单不再出现在列表与详情中，也不可再被审批。
     *
     * @param applyId 申请单ID
     * @return 操作结果
     */
    R<?> deleteChainApply(Long applyId);

    /**
     * 审批通过：落地产业链 + 环节行（BR-CHAIN-03）
     *
     * 要求：待审状态；拟挂行业（gbId/gbCode）必填；拟建环节序列 links_json 至少 1 条。
     * 落库的链：source_type=major_apply、chain_status=active、chainCode 按 IC-XXX 生成。
     *
     * @param applyId 申请单ID
     * @param auditUserId 审批人用户ID
     * @param reason 审批意见（可选）
     * @return 操作结果
     */
    R<?> approveChainApply(Long applyId, Long auditUserId, String reason);

    /**
     * 审批驳回：驳回理由必填
     *
     * @param applyId 申请单ID
     * @param auditUserId 审批人用户ID
     * @param reason 驳回理由（必填）
     * @return 操作结果
     */
    R<?> rejectChainApply(Long applyId, Long auditUserId, String reason);
}
