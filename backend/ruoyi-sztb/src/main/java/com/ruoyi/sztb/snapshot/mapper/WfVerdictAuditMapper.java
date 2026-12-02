package com.ruoyi.sztb.snapshot.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;

/**
 * 双闸门审核留痕 Mapper（模块 06）
 *
 * @author yly
 */
public interface WfVerdictAuditMapper extends BaseMapper<WfVerdictAudit>
{
    /**
     * 查询某审定记录的全部闸门留痕（按 ID 倒序，最新在前）
     *
     * @param verdictId 审定记录ID
     * @return 留痕列表
     */
    @Select("select id, verdict_id, batch_id, major_id, gate_type, auditor_user_id, auditor_dept, audit_result, reason, formal_check_json, sla_due_at, audit_time, round_no, create_by, create_time from wf_verdict_audit where verdict_id = #{verdictId} order by id desc")
    List<WfVerdictAudit> selectByVerdictId(@Param("verdictId") Long verdictId);
}
