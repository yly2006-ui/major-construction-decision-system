package com.ruoyi.sztb.snapshot.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSlaTask;

/**
 * SLA 流转待办 Mapper（模块 06）
 *
 * @author yly
 */
public interface EvalSlaTaskMapper extends BaseMapper<EvalSlaTask>
{
    /**
     * 超时扫描：running 且已过到期时间的待办（定时任务用）
     *
     * @param now 当前时间
     * @return 超时待办列表
     */
    @Select("select id, batch_id, biz_type, biz_id, title, owner_user_id, owner_role, owner_college_id, start_at, due_at, sla_workdays, warn_flag, escalate_level, escalate_to_user_id, task_status, closed_at, create_by, create_time, update_by, update_time from eval_sla_task where task_status = 'running' and due_at < #{now} "
            + "order by due_at")
    List<EvalSlaTask> selectOverdue(@Param("now") java.util.Date now);
}
