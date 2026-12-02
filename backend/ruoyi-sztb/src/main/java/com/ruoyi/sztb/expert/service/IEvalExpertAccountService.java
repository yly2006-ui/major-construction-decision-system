package com.ruoyi.sztb.expert.service;

import java.util.List;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertAccountVo;

/**
 * 专家账号服务（模块 05 ）
 *
 * 账号随批次创建、评审期结束自动停用。到期停用由定时任务调用
 * {@link #expireOverdueAccounts()} 完成。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalExpertAccountService
{
    /**
     * 查询专家账号列表
     *
     * @param query 查询条件（expertId / batchId / accountStatus / loginMode 精确，loginName 模糊）
     * @return 账号列表
     */
    List<EvalExpertAccount> selectAccountList(EvalExpertAccount query);

    /**
     * 按ID查询专家账号
     *
     * @param id 账号ID
     * @return 账号记录，不存在返回 null
     */
    EvalExpertAccount selectAccountById(Long id);

    /**
     * 新增专家账号
     *
     * 校验：专家必须存在；批次与登录名必填；同一批次内登录名唯一；
     * 同一批次内一名专家只能有一个账号；登录方式与账号状态须在字典内。
     *
     * @param account 账号记录
     * @return 影响行数
     */
    int insertAccount(EvalExpertAccount account);

    /**
     * 批量新增专家账号（评审期批量创建临时账号）
     *
     * 语义：**整批全成功或全回滚**（单事务）。任一条不合法，会回报是第几条、
     * 哪个专家/登录名、什么原因，便于一次性修完再提交。
     *
     * 逐条复用单条新增的同一套规则：专家存在性、登录名长度、字典值、启用/失效时间先后、
     * 同批次登录名唯一、一专家一批次一账号；并对**本次提交内部**的登录名/专家重复做自查重。
     * 每条落库后逐条写审计（EXPERT_ACCOUNT_ADD）。
     *
     * @param accounts 账号清单（一次最多 200 条）
     * @return 实际创建条数
     */
    int insertAccountBatch(List<EvalExpertAccount> accounts);

    /**
     * 修改专家账号
     *
     * 状态变为 enabled 时自动补 enable_at，变为 disabled/expired 时自动补 disabled_at。
     *
     * @param account 账号记录（id 必填）
     * @return 影响行数
     */
    int updateAccount(EvalExpertAccount account);

    /**
     * 删除专家账号（物理删除，本表无删除标志）
     *
     * @param id 账号ID
     * @return 影响行数
     */
    int deleteAccountById(Long id);

    /**
     * 把已到期的账号批量置为「已过期」并记录停用时间（定时任务入口）
     *
     * @return 本次处理的账号数
     */
    int expireOverdueAccounts();
    /**
     * 按若依用户ID查绑定的专家ID（登录归属校验用）
     *
     * @param userId 若依用户ID
     * @return 绑定的专家ID；未绑定返回 null
     */
    Long selectExpertIdByUserId(Long userId);

    /**
     * 为专家账号响应补齐展示用名称（专家 / 批次）
     *
     * <p>B 线业务表只存外键 ID，名称在 B 线 {@code eval_expert} 与 A 线 {@code eval_batch}。
     * 本方法把本页所有 ID 去重后一次性取回名称再回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * @param rows 已由 Convert 转换完成的账号响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalExpertAccountVo> rows);
}