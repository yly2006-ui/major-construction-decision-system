package com.ruoyi.sztb.support.service;

import java.math.BigDecimal;
import java.util.List;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;

/**
 * 参数服务接口（参数三件套的读取部分）
 *
 * 取值优先级：批次级 > 学年级 > 全局；均未配置时回退参数定义的默认值。
 * 需求 2.4 明确要求：阈值、权重、时限一律走参数表，禁止硬编码。
 *
 * @author yly
 */
public interface IEvalParamService
{
    /**
     * 取参数原始值（全局级）
     *
     * @param paramKey 参数键
     * @return 参数值；无配置且无默认值时返回 null
     */
    String getValue(String paramKey);

    /**
     * 取参数原始值（按学年/批次覆盖）
     *
     * @param paramKey 参数键
     * @param yearId 学年ID（可为 null）
     * @param batchId 批次ID（可为 null）
     * @return 参数值；无配置且无默认值时返回 null
     */
    String getValue(String paramKey, Long yearId, Long batchId);

    /**
     * 取数值型参数
     *
     * @param paramKey 参数键
     * @return 数值；无配置时返回 null
     */
    BigDecimal getDecimal(String paramKey);

    /**
     * 取数值型参数（带默认值，避免调用方到处判空）
     *
     * @param paramKey 参数键
     * @param defaultValue 兜底值
     * @return 数值
     */
    BigDecimal getDecimal(String paramKey, BigDecimal defaultValue);

    /**
     * 取布尔开关型参数（1/true 为真）
     *
     * @param paramKey 参数键
     * @param defaultValue 兜底值
     * @return 布尔值
     */
    boolean getBool(String paramKey, boolean defaultValue);

    /**
     * 取逗号分隔的列表型参数（自动去空格、忽略空项）
     *
     * @param paramKey 参数键
     * @return 列表，无配置返回空列表
     */
    List<String> getList(String paramKey);

    /**
     * 取参数定义（含名称、单位、变更级别等元信息）
     *
     * @param paramKey 参数键
     * @return 参数定义，不存在返回 null
     */
    EvalParamDef getDef(String paramKey);
}
