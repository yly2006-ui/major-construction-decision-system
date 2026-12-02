package com.ruoyi.sztb.expert.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;

/**
 * 专家账号 Mapper
 *
 * @author yly
 */
public interface EvalExpertAccountMapper extends BaseMapper<EvalExpertAccount>
{
    /**
     * 条件流转：仅当账号仍处于「预期状态」时才改为目标状态（并发幂等）
     *
     * 用于账号启停：多人同时对同一账号做启用/停用时，先读后写在并发下会让两次操作都通过校验，
     * 结果是两条启停留痕 + disabled_at / enable_at 被后写覆盖。
     *
     * 只负责状态与对应时间戳，**不动其他可编辑字段**（登录名/有效期等仍走 updateById），
     * 避免「只想改登录名」的请求被状态并发误伤。
     *
     * @param id 账号ID
     * @param nextStatus 目标状态
     * @param expectStatus 预期当前状态（校验时读到的那个）
     * @param enableAt 启用时间（非 enabled 时传 null，不改该列）
     * @param disabledAt 停用时间（非 disabled/expired 时传 null，不改该列）
     * @return 影响行数（1=抢占成功，0=已被他人处理）
     */
    @Update("<script>"
            + "update eval_expert_account "
            + "<set>"
            + "  account_status = #{nextStatus},"
            + "  <if test='enableAt != null'>enable_at = #{enableAt},</if>"
            + "  <if test='disabledAt != null'>disabled_at = #{disabledAt},</if>"
            + "  update_time = now() "
            + "</set>"
            + "where id = #{id} and account_status = #{expectStatus}"
            + "</script>")
    int updateStatusIfMatch(@Param("id") Long id,
                            @Param("nextStatus") String nextStatus,
                            @Param("expectStatus") String expectStatus,
                            @Param("enableAt") java.util.Date enableAt,
                            @Param("disabledAt") java.util.Date disabledAt);

    /**
     * 查询已到期但仍处于「已建号 / 已启用」的账号（定时任务用）
     *
     * 走 idx_ea_expire (account_status, expire_at) 索引。
     *
     * @param now 当前时间
     * @return 到期未停用的账号列表
     */
    @Select("select id, expert_id, user_id, batch_id, login_name, login_mode, account_status, enable_at, expire_at, disabled_at, create_by, create_time, update_by, update_time, remark from eval_expert_account "
            + "where account_status in ('created', 'enabled') and expire_at is not null and expire_at < #{now}")
    List<EvalExpertAccount> selectOverdue(@Param("now") java.util.Date now);

    /**
     * 统计批次是否存在（A 线表 eval_batch，B 线只读）
     *
     * 写账号前校验 batch_id 指向的批次真实存在（2026-09-26 补：A 线批次模块已上线）。
     *
     * @param batchId 批次ID
     * @return 条数（0=不存在）
     */
    @Select("select count(*) from eval_batch where batch_id = #{batchId}")
    long countBatchById(@Param("batchId") Long batchId);
}