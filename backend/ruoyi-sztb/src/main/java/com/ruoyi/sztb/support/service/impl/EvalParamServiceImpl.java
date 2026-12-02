package com.ruoyi.sztb.support.service.impl;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.mapper.EvalParamDefMapper;
import com.ruoyi.sztb.support.mapper.EvalParamValueMapper;
import com.ruoyi.sztb.support.service.IEvalParamService;
import lombok.extern.slf4j.Slf4j;

/**
 * 参数服务实现
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalParamServiceImpl implements IEvalParamService
{

    /** 全局兜底使用的学年/批次ID */
    private static final long GLOBAL_ID = 0L;

    @Autowired
    private EvalParamDefMapper paramDefMapper;

    @Autowired
    private EvalParamValueMapper paramValueMapper;

    @Override
    public String getValue(String paramKey)
    {
        return getValue(paramKey, null, null);
    }

    @Override
    public String getValue(String paramKey, Long yearId, Long batchId)
    {
        EvalParamValue hit = resolveValue(paramKey, yearId, batchId);
        if (hit != null && StringUtils.isNotEmpty(hit.getParamValue()))
        {
            return hit.getParamValue();
        }
        EvalParamDef def = getDef(paramKey);
        if (def != null && StringUtils.isNotEmpty(def.getDefaultValue()))
        {
            return def.getDefaultValue();
        }
        log.warn("参数未配置且无默认值：paramKey={}", paramKey);
        return null;
    }

    @Override
    public BigDecimal getDecimal(String paramKey)
    {
        return getDecimal(paramKey, null);
    }

    @Override
    public BigDecimal getDecimal(String paramKey, BigDecimal defaultValue)
    {
        String value = getValue(paramKey);
        if (StringUtils.isEmpty(value))
        {
            return defaultValue;
        }
        try
        {
            return new BigDecimal(value.trim());
        }
        catch (NumberFormatException e)
        {
            log.warn("参数值非数值，已回退默认值：paramKey={}, value={}", paramKey, value);
            return defaultValue;
        }
    }

    @Override
    public boolean getBool(String paramKey, boolean defaultValue)
    {
        String value = getValue(paramKey);
        if (StringUtils.isEmpty(value))
        {
            return defaultValue;
        }
        String normalized = value.trim();
        return "1".equals(normalized) || "true".equalsIgnoreCase(normalized) || "Y".equalsIgnoreCase(normalized);
    }

    @Override
    public List<String> getList(String paramKey)
    {
        List<String> result = new ArrayList<>();
        String value = getValue(paramKey);
        if (StringUtils.isEmpty(value))
        {
            return result;
        }
        for (String item : value.split(","))
        {
            if (StringUtils.isNotEmpty(item) && StringUtils.isNotEmpty(item.trim()))
            {
                result.add(item.trim());
            }
        }
        return result;
    }

    @Override
    public EvalParamDef getDef(String paramKey)
    {
        if (StringUtils.isEmpty(paramKey))
        {
            return null;
        }
        return paramDefMapper.selectOne(Wrappers.<EvalParamDef>lambdaQuery()
                .eq(EvalParamDef::getParamKey, paramKey)
                .last("limit 1"));
    }

    /**
     * 按优先级解析参数值：批次级 > 学年级 > 全局
     *
     * @param paramKey 参数键
     * @param yearId 学年ID
     * @param batchId 批次ID
     * @return 命中的参数值行；未命中返回 null
     */
    private EvalParamValue resolveValue(String paramKey, Long yearId, Long batchId)
    {
        if (StringUtils.isEmpty(paramKey))
        {
            return null;
        }
        List<EvalParamValue> candidates = paramValueMapper.selectList(Wrappers.<EvalParamValue>lambdaQuery()
                .eq(EvalParamValue::getParamKey, paramKey)
                .eq(EvalParamValue::getIsCurrent, "1"));
        if (candidates == null || candidates.isEmpty())
        {
            return null;
        }

        EvalParamValue globalHit = null;
        EvalParamValue yearHit = null;
        EvalParamValue batchHit = null;
        Date now = new Date();
        for (EvalParamValue candidate : candidates)
        {
            if (!inEffectiveWindow(candidate, now))
            {
                continue;
            }
            long candidateBatchId = candidate.getBatchId() == null ? GLOBAL_ID : candidate.getBatchId();
            long candidateYearId = candidate.getYearId() == null ? GLOBAL_ID : candidate.getYearId();
            if (candidateBatchId != GLOBAL_ID && batchId != null && candidateBatchId == batchId.longValue())
            {
                batchHit = candidate;
            }
            else if (candidateBatchId == GLOBAL_ID && candidateYearId != GLOBAL_ID && yearId != null
                    && candidateYearId == yearId.longValue())
            {
                yearHit = candidate;
            }
            else if (candidateBatchId == GLOBAL_ID && candidateYearId == GLOBAL_ID)
            {
                globalHit = candidate;
            }
        }
        if (batchHit != null)
        {
            return batchHit;
        }
        if (yearHit != null)
        {
            return yearHit;
        }
        return globalHit;
    }

    /**
     * 判断参数值是否在生效窗口内（空值视为不限制）
     *
     * @param value 参数值行
     * @param now 当前时间
     * @return 生效返回 true
     */
    private boolean inEffectiveWindow(EvalParamValue value, Date now)
    {
        if (value.getEffectiveFrom() != null && value.getEffectiveFrom().after(now))
        {
            return false;
        }
        return value.getEffectiveTo() == null || !value.getEffectiveTo().before(now);
    }
}
