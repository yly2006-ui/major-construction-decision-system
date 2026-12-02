package com.ruoyi.sztb.imp.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.create.ImpBatchCreate;
import com.ruoyi.sztb.imp.domain.query.ImpBatchQuery;
import com.ruoyi.sztb.imp.domain.update.ImpBatchReject;
import com.ruoyi.sztb.imp.domain.vo.ImpBatchVo;

/**
 * 导入批次服务（模块 03 / T03-1、BR-DQ-01、BR-DQ-02）
 *
 * 四步流程的编排者：
 * <pre>
 *   ① 上传   POST /sztb/imp/import          → upload()
 *   ② 校验   同上（同一事务内同步完成，不单独暴露接口）
 *   ③ 差异确认 POST /sztb/imp/import/confirm/{id} → confirm()
 *   ④ 定格入库 同上
 * </pre>
 * 另有出口 reject()：差异报告出来后判定这批数据不可用，驳回重传。
 *
 * @author ocy
 */
public interface IImpBatchService
{
    /**
     * 分页查询导入批次（历史队列）
     *
     * @param query 查询条件（学年 / 评审批次 / 数据类型 / 状态 / 步骤 / 文件）
     * @return 分页结果
     */
    TableDataInfo<ImpBatchVo> pageQuery(ImpBatchQuery query);

    /**
     * 查询导入批次详情（含差异报告摘要 diffJson）
     *
     * @param importId 导入批次ID
     * @return 批次详情；不存在返回业务错误
     */
    R<ImpBatchVo> detail(Long importId);

    /**
     * 上传并解析导入源文件（四步流程的第 1+2 步）
     *
     * 先落 imp_batch（status=diff_confirm、step=3），再把手上的行分别写进
     * imp_row_data（通过）与 imp_error_row（失败）—— 整个动作在一个事务里，
     * 任一步失败则整批回滚，不会留下「批次建了但行没进去」的半成品。
     *
     * @param create 上传参数（学年 / 数据类型 / 源文件ID 等）
     * @return 解析后的批次（含 totalRows / okRows / failRows 与差异报告）
     */
    R<ImpBatchVo> upload(ImpBatchCreate create);

    /**
     * 差异确认并定格入库（四步流程的第 3+4 步）
     *
     * 差异报告只读，确认动作本身不改任何行数据，只把批次推进到 stored
     * 并记下确认人与入库时间。只有 stored 的批次，其行才算「既有数据」。
     *
     * @param importId 导入批次ID
     * @return 操作结果
     */
    R<?> confirm(Long importId);

    /**
     * 驳回导入批次
     *
     * 已入库（stored）的批次不可驳回 —— 它已经是模块 04 招生图 / 就业图的数据来源，
     * 作废会让图缺数；确需重导请走 2.0 的数据重导二级审批（BR-SYS-04）。
     *
     * @param importId 导入批次ID
     * @param reject 驳回参数（理由必填）
     * @return 操作结果
     */
    R<?> reject(Long importId, ImpBatchReject reject);
}
