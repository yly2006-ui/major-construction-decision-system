package com.ruoyi.sztb.expert.service;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertVo;

/**
 * 专家档案服务（模块 05）
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalExpertService
{
    /**
     * 查询专家档案列表
     *
     * 只返回未删除（del_flag=0）的记录。
     *
     * @param query 查询条件（expertCode/expertName/orgName 模糊，expertType/expertStatus 精确）
     * @return 专家列表
     */
    List<EvalExpert> selectExpertList(EvalExpert query);

    /**
     * 按ID查询专家档案
     *
     * @param expertId 专家ID
     * @return 专家档案，不存在或已删除返回 null
     */
    EvalExpert selectExpertById(Long expertId);

    /**
     * 批量查询实际存在的专家 ID（仅未删除，del_flag=0）
     *
     * 供批量建号等场景做存在性校验：一次查库替代循环内逐条查询，避免 N+1。
     *
     * @param expertIds 待校验的专家 ID 集合
     * @return 实际存在的专家 ID 集合；入参为空时返回空集合
     */
    Set<Long> selectExistingExpertIds(Collection<Long> expertIds);

    /**
     * 新增专家档案
     *
     * expert_code 留空时按 EXP-XXX 自动生成并保证不与现有编码冲突。
     *
     * @param expert 专家档案
     * @return 影响行数
     */
    int insertExpert(EvalExpert expert);

    /**
     * 修改专家档案
     *
     * 专家编码不允许修改——它是对外标识，且被下游单据引用。
     *
     * @param expert 专家档案（expertId 必填）
     * @return 影响行数
     */
    int updateExpert(EvalExpert expert);

    /**
     * 删除专家档案（逻辑删除）
     *
     * 已参与评审（有任务分配或评分记录）的专家不允许删除，
     * 否则那些记录会指向一个已删除的专家，只能改为停用。
     *
     * @param expertId 专家ID
     * @return 影响行数
     */
    int deleteExpertById(Long expertId);

    /**
     * 专家列表/详情富化：批量补 COI 关系数 / 挂靠企业名称 / COI 状态
     *
     * 补评审专家列表的三个派生列（COI 关系数 / 挂靠企业 / COI 状态）：
     * 关系数与挂靠企业来自企业关系台账，COI 状态取该专家名下全部分配单的最坏值。
     * 整页两次批量查询，无 N+1。
     *
     * @param rows 专家响应列表（原地回填）
     */
    void fillExpertListExtras(List<EvalExpertVo> rows);
}
