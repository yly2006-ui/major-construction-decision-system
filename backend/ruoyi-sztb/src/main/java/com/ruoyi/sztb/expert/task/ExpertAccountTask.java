package com.ruoyi.sztb.expert.task;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家账号到期停用定时任务
 *
 * 评审期结束后把到期的专家账号置为「已过期」并记录停用时间。
 *
 * 注册方式：在「系统监控 → 定时任务」里新增，调用目标写
 * {@code expertAccountTask.expireOverdueAccounts()}，
 * cron 建议每日凌晨执行一次（如 {@code 0 30 1 * * ?}）。
 * 对应的初始化脚本见 {@code sql/sztb-init-b-line.sql} 第四段
 * （菜单 2067~2070 + sys_job：job_id=100、cron 0 30 1 * * ?）。
 *
 * 说明：本方法无登录上下文，审计日志的操作人会记为 system。
 *
 * @author yly
 */
@Component("expertAccountTask")
@Slf4j
public class ExpertAccountTask
{

    @Autowired
    private IEvalExpertAccountService evalExpertAccountService;

    /**
     * 扫描并停用已到期的专家账号
     */
    public void expireOverdueAccounts()
    {
        log.info("开始执行专家账号到期扫描");
        int handled = evalExpertAccountService.expireOverdueAccounts();
        log.info("专家账号到期扫描结束，共停用 {} 个账号", handled);
    }
}
