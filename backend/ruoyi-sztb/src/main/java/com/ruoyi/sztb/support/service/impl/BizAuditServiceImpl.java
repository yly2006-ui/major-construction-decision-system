package com.ruoyi.sztb.support.service.impl;

import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.model.LoginUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.common.utils.ip.IpUtils;
import com.ruoyi.sztb.support.domain.entity.BizAuditLog;
import com.ruoyi.sztb.support.mapper.BizAuditLogMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import lombok.extern.slf4j.Slf4j;

/**
 * 审计日志服务实现
 *
 * 一致性保障：三个写方法都以 Propagation.MANDATORY 传播，强制要求调用方已开启事务。
 * 若调用方没有事务，Spring 会在写入前直接抛 IllegalTransactionStateException，
 * 从而避免出现「审计记了、业务没发生」的孤儿日志。
 *
 * @author yly
 */
@Service
@Slf4j
public class BizAuditServiceImpl implements IBizAuditService
{

    /** 无登录上下文时的兜底操作人（定时任务、系统内部调用） */
    private static final String SYSTEM_OPERATOR = "system";

    /** 非敏感操作 */
    private static final String FLAG_NO = "0";

    /** 敏感操作 */
    private static final String FLAG_YES = "1";

    /** operator_role 列长度上限 */
    private static final int ROLE_MAX_LENGTH = 24;

    /** operator_name 列长度上限 */
    private static final int NAME_MAX_LENGTH = 50;

    /** operator_ip 列长度上限 */
    private static final int IP_MAX_LENGTH = 64;

    /** IP 无法识别时的占位值，统一按空处理 */
    private static final String IP_UNKNOWN = "unknown";

    @Autowired
    private BizAuditLogMapper bizAuditLogMapper;

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public void record(BizAuditLog auditLog)
    {
        if (auditLog == null)
        {
            throw new ServiceException("审计日志对象不能为空");
        }
        if (StringUtils.isEmpty(auditLog.getBizModule()))
        {
            throw new ServiceException("审计日志缺少业务模块：bizModule");
        }
        if (StringUtils.isEmpty(auditLog.getAction()))
        {
            throw new ServiceException("审计日志缺少动作：action");
        }
        fillOperator(auditLog);
        bizAuditLogMapper.insert(auditLog);
        log.debug("审计日志已写入：id={}, module={}, action={}, bizType={}, bizId={}", auditLog.getId(),
                auditLog.getBizModule(), auditLog.getAction(), auditLog.getBizType(), auditLog.getBizId());
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public BizAuditLog record(String bizModule, String action, String bizType, Long bizId, String bizCode)
    {
        return recordChange(bizModule, action, bizType, bizId, bizCode, null, null, false);
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY, rollbackFor = Exception.class)
    public BizAuditLog recordChange(String bizModule, String action, String bizType, Long bizId, String bizCode,
            Object before, Object after, boolean sensitive)
    {
        BizAuditLog auditLog = new BizAuditLog();
        auditLog.setBizModule(bizModule);
        auditLog.setAction(action);
        auditLog.setBizType(bizType);
        auditLog.setBizId(bizId);
        auditLog.setBizCode(bizCode);
        auditLog.setBeforeJson(toJson(before));
        auditLog.setAfterJson(toJson(after));
        auditLog.setSensitiveFlag(sensitive ? FLAG_YES : FLAG_NO);
        record(auditLog);
        return auditLog;
    }

    @Override
    public List<BizAuditLog> selectAuditLogList(BizAuditLog query)
    {
        BizAuditLog condition = query == null ? new BizAuditLog() : query;
        return bizAuditLogMapper.selectList(Wrappers.<BizAuditLog>lambdaQuery()
                .eq(StringUtils.isNotEmpty(condition.getBizModule()), BizAuditLog::getBizModule, condition.getBizModule())
                .eq(StringUtils.isNotEmpty(condition.getAction()), BizAuditLog::getAction, condition.getAction())
                .eq(StringUtils.isNotEmpty(condition.getBizType()), BizAuditLog::getBizType, condition.getBizType())
                .eq(condition.getBizId() != null, BizAuditLog::getBizId, condition.getBizId())
                .eq(condition.getOperatorUserId() != null, BizAuditLog::getOperatorUserId, condition.getOperatorUserId())
                .eq(StringUtils.isNotEmpty(condition.getSensitiveFlag()), BizAuditLog::getSensitiveFlag,
                        condition.getSensitiveFlag())
                .orderByDesc(BizAuditLog::getOperateTime)
                .orderByDesc(BizAuditLog::getId));
    }

    @Override
    public BizAuditLog selectAuditLogById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return bizAuditLogMapper.selectById(id);
    }

    /**
     * 填充操作人、操作时间、IP 与敏感标志默认值
     *
     * @param auditLog 审计日志
     */
    private void fillOperator(BizAuditLog auditLog)    {
        auditLog.setOperateTime(new Date());
        if (StringUtils.isEmpty(auditLog.getSensitiveFlag()))
        {
            auditLog.setSensitiveFlag(FLAG_NO);
        }
        String ip = resolveIp();
        if (StringUtils.isNotEmpty(ip))
        {
            auditLog.setOperatorIp(truncate(ip, IP_MAX_LENGTH));
        }
        try
        {
            LoginUser loginUser = SecurityUtils.getLoginUser();
            if (loginUser != null && loginUser.getUser() != null)
            {
                auditLog.setOperatorUserId(loginUser.getUserId());
                auditLog.setOperatorName(truncate(loginUser.getUser().getNickName(), NAME_MAX_LENGTH));
                auditLog.setOperatorRole(truncate(resolveRole(loginUser), ROLE_MAX_LENGTH));
                return;
            }
        }
        catch (Exception e)
        {
            log.debug("无登录上下文，审计操作人记为 {}", SYSTEM_OPERATOR, e);
        }
        auditLog.setOperatorName(SYSTEM_OPERATOR);
    }

    /**
     * 取当前登录用户的角色标识（多角色以逗号连接，超长截断）
     *
     * @param loginUser 登录用户
     * @return 角色标识串，取不到返回 null
     */
    private String resolveRole(LoginUser loginUser)
    {
        List<SysRole> roles = loginUser.getUser().getRoles();
        if (roles == null || roles.isEmpty())
        {
            return null;
        }
        StringBuilder builder = new StringBuilder();
        for (SysRole role : roles)
        {
            if (StringUtils.isEmpty(role.getRoleKey()))
            {
                continue;
            }
            if (builder.length() > 0)
            {
                builder.append(",");
            }
            builder.append(role.getRoleKey());
            if (builder.length() >= ROLE_MAX_LENGTH)
            {
                break;
            }
        }
        return builder.length() == 0 ? null : builder.toString();
    }

    /**
     * 取操作 IP；无请求上下文（定时任务、异步线程）时返回 null
     *
     * @return 操作 IP，取不到返回 null
     */
    private String resolveIp()
    {
        try
        {
            String ip = IpUtils.getIpAddr();
            if (StringUtils.isEmpty(ip) || IP_UNKNOWN.equalsIgnoreCase(ip))
            {
                return null;
            }
            return ip;
        }
        catch (Exception e)
        {
            log.debug("获取操作IP失败，本条审计不记录IP", e);
            return null;
        }
    }

    /**
     * 对象序列化为 JSON 文本；失败时降级为 null（宁可丢快照，也不让业务失败）
     *
     * @param value 待序列化对象
     * @return JSON 文本，入参为空或序列化失败返回 null
     */
    private String toJson(Object value)
    {
        if (value == null)
        {
            return null;
        }
        try
        {
            return JSON.toJSONString(value);
        }
        catch (Exception e)
        {
            log.warn("审计变更快照序列化失败，该字段留空：type={}", value.getClass().getName(), e);
            return null;
        }
    }

    /**
     * 按列长度截断字符串
     *
     * @param value 原值
     * @param maxLength 最大长度
     * @return 截断后的值
     */
    private String truncate(String value, int maxLength)
    {
        if (value == null || value.length() <= maxLength)
        {
            return value;
        }
        return value.substring(0, maxLength);
    }
}
