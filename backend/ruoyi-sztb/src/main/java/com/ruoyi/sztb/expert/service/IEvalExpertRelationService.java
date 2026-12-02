package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertRelation;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertRelationVo;

/**
 * 专家企业关系服务（模块 05）
 *
 * 关系数据是 COI 利益冲突自动比对的输入，登记必须准确：
 * 要么指向共享企业库里真实存在的企业，要么明确标记为"企业未入库"并给出名称文本。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalExpertRelationService
{
    /**
     * 查询专家企业关系列表
     *
     * @param query 查询条件（expertId / entId / relationType 精确，entNameText 模糊）
     * @return 关系列表
     */
    List<EvalExpertRelation> selectRelationList(EvalExpertRelation query);

    /**
     * 按ID查询专家企业关系
     *
     * @param id 关系ID
     * @return 关系记录，不存在返回 null
     */
    EvalExpertRelation selectRelationById(Long id);

    /**
     * 新增专家企业关系
     *
     * 校验：专家必须存在且未删除；关系类型须在字典内；
     * entId=0 时必须填 entNameText；entId>0 时该企业必须在共享企业库中存在；
     * 同一专家对同一企业的同一种关系类型只能有一条。
     *
     * @param relation 关系记录
     * @return 影响行数
     */
    int insertRelation(EvalExpertRelation relation);

    /**
     * 修改专家企业关系
     *
     * 改动专家/企业/关系类型时会重新做唯一性校验（排除自身）。
     *
     * @param relation 关系记录（id 必填）
     * @return 影响行数
     */
    int updateRelation(EvalExpertRelation relation);

    /**
     * 删除专家企业关系（物理删除，本表无删除标志）
     *
     * @param id 关系ID
     * @return 影响行数
     */
    int deleteRelationById(Long id);

    /**
     * 为专家企业关系响应补齐展示用名称（专家）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert}。本方法把本页所有 ID 去重后
     * 一次性取回名称再回填，<b>不是逐行查库</b>。单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的关系响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalExpertRelationVo> rows);
}
