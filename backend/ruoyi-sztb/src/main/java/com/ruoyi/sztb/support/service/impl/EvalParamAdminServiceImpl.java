package com.ruoyi.sztb.support.service.impl;

import java.math.BigDecimal;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbParamKeys;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.entity.EvalParamLog;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.domain.dto.ParamValueChangeBo;
import com.ruoyi.sztb.support.domain.vo.EvalParamValueVo;
import com.ruoyi.sztb.support.mapper.EvalParamDefMapper;
import com.ruoyi.sztb.support.mapper.EvalParamLogMapper;
import com.ruoyi.sztb.support.mapper.EvalParamValueMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IEvalParamAdminService;
import com.ruoyi.sztb.support.service.IEvalParamService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 参数管理端服务实现（模块 08）
 *
 * <p>一致性设计：
 * <ol>
 *   <li>所有写方法都在单事务内，并调用 {@code IBizAuditService}（传播级别 MANDATORY）写统一审计；</li>
 *   <li>参数值采用版本化追加——旧版本退役、新版本插入，不原地改值，
 *       与 {@code eval_param_value} 的唯一键 (param_key, year_id, batch_id, param_version) 保持一致；</li>
 *   <li>删除参数定义前先检查是否已被参数值 / 变更历史引用，有引用则拒绝，杜绝孤儿数据。</li>
 * </ol>
 *
 * <p>参数变更由超管自行修改、自行生效，不做二级审批校验。
 * {@code change_level}（含 L2 敏感参数标记）、{@code approve1_user_id}、{@code approve2_user_id}
 * 三个字段当前不参与放行判断，将来启用审批链时再补。
 * 变更仍写 {@code eval_param_log} 与 {@code biz_audit_log}（{@code sensitive_flag} 照常标记，仅作审计标签）。
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalParamAdminServiceImpl implements IEvalParamAdminService
{

    /** 全局兜底/不绑定批次的ID（与表设计一致，用 0 而非 NULL） */
    private static final long GLOBAL_ID = 0L;

    /** 全局兜底作用域的展示名（year_id / batch_id 为 0 时给前端显示这个，而不是裸的 0） */
    private static final String GLOBAL_LABEL = "全局";

    /** 是 */
    private static final String FLAG_YES = "1";

    /** 否 */
    private static final String FLAG_NO = "0";

    /** 参数状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 变更敏感级别：普通 */
    private static final String CHANGE_LEVEL_NORMAL = "1";

    /** 变更敏感级别：需二级审批 */
    private static final String CHANGE_LEVEL_APPROVAL = "2";

    /** 值类型：数值 */
    private static final String TYPE_DECIMAL = "decimal";

    /** 值类型：比率 */
    private static final String TYPE_RATIO = "ratio";

    /** 值类型：布尔 */
    private static final String TYPE_BOOL = "bool";

    /** 值类型：日期 */
    private static final String TYPE_DATE = "date";

    /** 值类型：JSON */
    private static final String TYPE_JSON = "json";

    /** 参数值列长度上限 */
    private static final int VALUE_MAX_LENGTH = 200;

    /** 参数键列长度上限 */
    private static final int KEY_MAX_LENGTH = 64;

    /** 参数名称列长度上限 */
    private static final int NAME_MAX_LENGTH = 100;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_PARAM_DEF = "eval_param_def";

    @Autowired
    private EvalParamDefMapper paramDefMapper;

    @Autowired
    private EvalParamValueMapper paramValueMapper;

    @Autowired
    private EvalParamLogMapper paramLogMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    // ==================== 参数定义 ====================

    @Override
    public List<EvalParamDef> selectDefList(EvalParamDef query)
    {
        EvalParamDef condition = query == null ? new EvalParamDef() : query;
        return paramDefMapper.selectList(Wrappers.<EvalParamDef>lambdaQuery()
                .like(StringUtils.isNotEmpty(condition.getParamKey()), EvalParamDef::getParamKey, condition.getParamKey())
                .like(StringUtils.isNotEmpty(condition.getParamName()), EvalParamDef::getParamName, condition.getParamName())
                .eq(StringUtils.isNotEmpty(condition.getParamGroup()), EvalParamDef::getParamGroup, condition.getParamGroup())
                .eq(StringUtils.isNotEmpty(condition.getStatus()), EvalParamDef::getStatus, condition.getStatus())
                .orderByAsc(EvalParamDef::getParamGroup)
                .orderByAsc(EvalParamDef::getParamKey));
    }

    @Override
    public EvalParamDef selectDefById(Long paramId)
    {
        if (paramId == null)
        {
            return null;
        }
        return paramDefMapper.selectById(paramId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertDef(EvalParamDef def)
    {
        validateDef(def);
        if (countDefByKey(def.getParamKey()) > 0)
        {
            throw new ServiceException(StringUtils.format("参数键已存在：{}", def.getParamKey()));
        }
        def.setParamId(null);
        if (StringUtils.isEmpty(def.getStatus()))
        {
            def.setStatus(STATUS_NORMAL);
        }
        if (StringUtils.isEmpty(def.getChangeLevel()))
        {
            def.setChangeLevel(CHANGE_LEVEL_NORMAL);
        }
        int rows = paramDefMapper.insert(def);
        bizAuditService.recordChange(SztbAuditModule.PARAM, SztbAuditAction.PARAM_DEF_ADD, BIZ_TYPE_PARAM_DEF,
                def.getParamId(), def.getParamKey(), null, def, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateDef(EvalParamDef def)
    {
        if (def == null || def.getParamId() == null)
        {
            throw new ServiceException("参数ID不能为空");
        }
        EvalParamDef existing = selectDefById(def.getParamId());
        if (existing == null)
        {
            throw new ServiceException("参数不存在");
        }
        if (StringUtils.isNotEmpty(def.getParamKey()) && !def.getParamKey().equals(existing.getParamKey()))
        {
            throw new ServiceException("参数键不允许修改，如需变更请停用后新建");
        }
        // 部分更新：把校验必需字段按原值补齐后再校验，
        // 否则「只改默认值」这种请求会被误判为「参数名称不能为空」
        def.setParamKey(existing.getParamKey());
        if (StringUtils.isEmpty(def.getParamName()))
        {
            def.setParamName(existing.getParamName());
        }
        if (StringUtils.isEmpty(def.getParamGroup()))
        {
            def.setParamGroup(existing.getParamGroup());
        }
        if (StringUtils.isEmpty(def.getValueType()))
        {
            def.setValueType(existing.getValueType());
        }
        validateDef(def);

        int rows = paramDefMapper.updateById(def);
        EvalParamDef updated = selectDefById(def.getParamId());
        bizAuditService.recordChange(SztbAuditModule.PARAM, SztbAuditAction.PARAM_DEF_EDIT, BIZ_TYPE_PARAM_DEF,
                def.getParamId(), existing.getParamKey(), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteDefById(Long paramId)
    {
        EvalParamDef existing = selectDefById(paramId);
        if (existing == null)
        {
            throw new ServiceException("参数不存在");
        }
        long valueCount = paramValueMapper.selectCount(Wrappers.<EvalParamValue>lambdaQuery()
                .eq(EvalParamValue::getParamId, paramId));
        if (valueCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该参数下已有 {} 条参数值，删除会产生孤儿数据；如需停用请把状态改为停用", valueCount));
        }
        long logCount = paramLogMapper.selectCount(Wrappers.<EvalParamLog>lambdaQuery()
                .eq(EvalParamLog::getParamId, paramId));
        if (logCount > 0)
        {
            throw new ServiceException(StringUtils.format(
                    "该参数已有 {} 条变更历史，删除会产生孤儿数据；如需停用请把状态改为停用", logCount));
        }
        int rows = paramDefMapper.deleteById(paramId);
        bizAuditService.recordChange(SztbAuditModule.PARAM, SztbAuditAction.PARAM_DEF_DELETE, BIZ_TYPE_PARAM_DEF,
                paramId, existing.getParamKey(), existing, null, false);
        log.info("参数定义已删除：paramId={}, paramKey={}", paramId, existing.getParamKey());
        return rows;
    }

    // ==================== 参数值 ====================

    @Override
    public List<EvalParamValue> selectValueList(EvalParamValue query)
    {
        EvalParamValue condition = query == null ? new EvalParamValue() : query;
        return paramValueMapper.selectList(Wrappers.<EvalParamValue>lambdaQuery()
                .eq(StringUtils.isNotEmpty(condition.getParamKey()), EvalParamValue::getParamKey, condition.getParamKey())
                .eq(condition.getParamId() != null, EvalParamValue::getParamId, condition.getParamId())
                .eq(condition.getYearId() != null, EvalParamValue::getYearId, condition.getYearId())
                .eq(condition.getBatchId() != null, EvalParamValue::getBatchId, condition.getBatchId())
                .eq(StringUtils.isNotEmpty(condition.getIsCurrent()), EvalParamValue::getIsCurrent, condition.getIsCurrent())
                .orderByDesc(EvalParamValue::getId));
    }

    @Override
    public List<EvalParamValue> selectValueHistory(String paramKey, Long yearId, Long batchId)
    {
        if (StringUtils.isEmpty(paramKey))
        {
            throw new ServiceException("参数键不能为空");
        }
        return paramValueMapper.selectList(Wrappers.<EvalParamValue>lambdaQuery()
                .eq(EvalParamValue::getParamKey, paramKey)
                .eq(EvalParamValue::getYearId, normalizeScopeId(yearId))
                .eq(EvalParamValue::getBatchId, normalizeScopeId(batchId))
                .orderByDesc(EvalParamValue::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EvalParamValue changeValue(ParamValueChangeBo bo)
    {
        if (bo == null || StringUtils.isEmpty(bo.getParamKey()))
        {
            throw new ServiceException("参数键不能为空");
        }
        String paramKey = bo.getParamKey().trim();
        long yearId = normalizeScopeId(bo.getYearId());
        long batchId = normalizeScopeId(bo.getBatchId());

        // 1. 参数定义必须存在且启用
        EvalParamDef def = evalParamService.getDef(paramKey);
        if (def == null)
        {
            throw new ServiceException(StringUtils.format("参数不存在：{}", paramKey));
        }
        if (!STATUS_NORMAL.equals(def.getStatus()))
        {
            throw new ServiceException(StringUtils.format("参数已停用，不允许变更：{}", paramKey));
        }

        // 2. 新值按 value_type 校验
        String newValue = normalizeAndValidateValue(def, bo.getParamValue());

        // 3. 敏感参数标记（只用于审计 sensitive_flag，不做强制拦截）
        //    参数变更由超管自行生效，不校验审批人；
        //    change_level / approve1_user_id / approve2_user_id 三个字段当前不参与放行判断，
        //    前端若传审批人仍会原样落 eval_param_log。
        boolean sensitive = CHANGE_LEVEL_APPROVAL.equals(def.getChangeLevel());

        // 4. 定位当前生效版本，取旧值
        EvalParamValue current = findCurrent(paramKey, yearId, batchId);
        String oldValue = current == null ? def.getDefaultValue() : current.getParamValue();
        if (newValue.equals(oldValue))
        {
            throw new ServiceException("新值与当前值相同，无需变更");
        }

        Date now = DateUtils.getNowDate();

        // 旧版本退役：不原地改值，历史版本才能保持可复算
        if (current != null)
        {
            EvalParamValue retire = new EvalParamValue();
            retire.setId(current.getId());
            retire.setIsCurrent(FLAG_NO);
            retire.setEffectiveTo(now);
            paramValueMapper.updateById(retire);
        }

        // 6. 插入新版本
        EvalParamValue created = new EvalParamValue();
        created.setParamId(def.getParamId());
        created.setParamKey(paramKey);
        created.setYearId(yearId);
        created.setBatchId(batchId);
        created.setParamValue(newValue);
        created.setParamVersion(nextVersion());
        created.setEffectiveFrom(now);
        created.setIsCurrent(FLAG_YES);
        created.setChangeReason(bo.getChangeReason());
        created.setChangeUserId(SecurityUtils.getUserId());
        created.setChangeTime(now);
        paramValueMapper.insert(created);

        // 7. 参数变更历史（参数可复算的证据中心）
        EvalParamLog changeLog = new EvalParamLog();
        changeLog.setParamId(def.getParamId());
        changeLog.setParamKey(paramKey);
        changeLog.setYearId(yearId);
        changeLog.setBatchId(batchId);
        changeLog.setOldValue(oldValue);
        changeLog.setNewValue(newValue);
        changeLog.setUnit(def.getUnit());
        changeLog.setChangeReason(bo.getChangeReason());
        changeLog.setApprove1UserId(bo.getApprove1UserId());
        changeLog.setApprove2UserId(bo.getApprove2UserId());
        changeLog.setOperatorUserId(SecurityUtils.getUserId());
        changeLog.setChangeTime(now);
        paramLogMapper.insert(changeLog);

        // 8. 统一审计（敏感参数标记 sensitive_flag=1）
        bizAuditService.recordChange(SztbAuditModule.PARAM, SztbAuditAction.PARAM_CHANGE, BIZ_TYPE_PARAM_DEF,
                def.getParamId(), paramKey, valueSnapshot(oldValue), valueSnapshot(newValue), sensitive);

        log.info("参数已变更：paramKey={}, scope(year={},batch={}), {} -> {}, version={}", paramKey, yearId, batchId,
                oldValue, newValue, created.getParamVersion());
        return created;
    }

    @Override
    public void fillDisplayNames(List<EvalParamValueVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> yearIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        Set<Long> userIds = new HashSet<>();
        for (EvalParamValueVo row : rows)
        {
            if (isRealScopeId(row.getYearId()))
            {
                yearIds.add(row.getYearId());
            }
            if (isRealScopeId(row.getBatchId()))
            {
                batchIds.add(row.getBatchId());
            }
            // 变更人同走 scope 哨兵口径：0 表示系统自动变更，没有真实用户，不参与查询
            if (isRealScopeId(row.getChangeUserId()))
            {
                userIds.add(row.getChangeUserId());
            }
        }
        // 三次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> yearNames = orgNameService.yearNames(yearIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        Map<Long, String> userNames = orgNameService.userNames(userIds);
        for (EvalParamValueVo row : rows)
        {
            row.setYearName(scopeDisplayName(row.getYearId(), yearNames));
            row.setBatchName(scopeDisplayName(row.getBatchId(), batchNames));
            row.setChangeUserName(userNames.get(row.getChangeUserId()));
        }
    }

    /**
     * 参数作用域ID是否为真实的学年/批次
     *
     * <p>参数表的 {@code year_id} / {@code batch_id} 用 {@link #GLOBAL_ID}（0）表示全局兜底，
     * 库里并没有 id=0 的学年/批次行，这类值不参与名称查询。
     *
     * @param scopeId 作用域ID
     * @return 是真实ID返回 true
     */
    private boolean isRealScopeId(Long scopeId)
    {
        return scopeId != null && scopeId != GLOBAL_ID;
    }

    /**
     * 参数作用域ID → 展示名
     *
     * <p>{@link #GLOBAL_ID}（0）显示「全局」，其余查名称映射。
     * 不加这层的话前端会看到「学年：0 / 批次：0」，等于把兜底编码当成了业务值。
     *
     * @param scopeId 作用域ID
     * @param names 名称映射
     * @return 展示名；scopeId 为 null 返回 null，查不到名称返回 null
     */
    private String scopeDisplayName(Long scopeId, Map<Long, String> names)
    {
        if (scopeId == null)
        {
            return null;
        }
        return scopeId == GLOBAL_ID ? GLOBAL_LABEL : names.get(scopeId);
    }

    // ==================== 内部方法 ====================

    /**
     * 参数定义合法性校验
     *
     * @param def 参数定义
     */
    private void validateDef(EvalParamDef def)
    {
        if (def == null)
        {
            throw new ServiceException("参数定义不能为空");
        }
        if (StringUtils.isEmpty(def.getParamKey()))
        {
            throw new ServiceException("参数键不能为空");
        }
        if (def.getParamKey().length() > KEY_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("参数键长度不能超过 {} 个字符", KEY_MAX_LENGTH));
        }
        if (StringUtils.isEmpty(def.getParamName()))
        {
            throw new ServiceException("参数名称不能为空");
        }
        if (def.getParamName().length() > NAME_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("参数名称长度不能超过 {} 个字符", NAME_MAX_LENGTH));
        }
        if (StringUtils.isEmpty(def.getParamGroup())
                || sztbDictMapper.existsDictValue(SztbParamKeys.DICT_PARAM_GROUP, def.getParamGroup()) == null)
        {
            throw new ServiceException(StringUtils.format("参数组非法：{}", def.getParamGroup()));
        }
        if (StringUtils.isEmpty(def.getValueType())
                || sztbDictMapper.existsDictValue(SztbParamKeys.DICT_PARAM_VALUE_TYPE, def.getValueType()) == null)
        {
            throw new ServiceException(StringUtils.format("值类型非法：{}", def.getValueType()));
        }
        if (StringUtils.isNotEmpty(def.getChangeLevel()) && !CHANGE_LEVEL_NORMAL.equals(def.getChangeLevel())
                && !CHANGE_LEVEL_APPROVAL.equals(def.getChangeLevel()))
        {
            throw new ServiceException("变更敏感级别只能是 1（普通）或 2（需二级审批）");
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 敏感参数的两名审批人校验（必须两人、互不相同、非操作人本人）当前未启用：
    // 参数变更由超管自行生效。后续启用二级审批时，在 changeValue 敏感标记处补上校验即可。
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * 按参数的值类型归一化并校验新值
     *
     * @param def 参数定义
     * @param rawValue 原始值
     * @return 去空格后的合法值
     */
    private String normalizeAndValidateValue(EvalParamDef def, String rawValue)
    {
        if (StringUtils.isEmpty(rawValue))
        {
            throw new ServiceException("参数值不能为空");
        }
        String value = rawValue.trim();
        if (value.length() > VALUE_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("参数值长度不能超过 {} 个字符", VALUE_MAX_LENGTH));
        }
        String type = def.getValueType();
        if (TYPE_DECIMAL.equals(type) || TYPE_RATIO.equals(type))
        {
            try
            {
                new BigDecimal(value);
            }
            catch (NumberFormatException e)
            {
                throw new ServiceException(StringUtils.format("参数 {} 要求数值，当前值非法：{}", def.getParamKey(), value));
            }
        }
        else if (TYPE_BOOL.equals(type))
        {
            boolean valid = FLAG_YES.equals(value) || FLAG_NO.equals(value) || "true".equalsIgnoreCase(value)
                    || "false".equalsIgnoreCase(value);
            if (!valid)
            {
                throw new ServiceException(StringUtils.format("参数 {} 要求布尔值（1/0 或 true/false），当前值非法：{}",
                        def.getParamKey(), value));
            }
        }
        else if (TYPE_DATE.equals(type))
        {
            if (DateUtils.parseDate(value) == null)
            {
                throw new ServiceException(StringUtils.format("参数 {} 要求日期（yyyy-MM-dd），当前值非法：{}",
                        def.getParamKey(), value));
            }
        }
        else if (TYPE_JSON.equals(type))
        {
            try
            {
                JSON.parse(value);
            }
            catch (Exception e)
            {
                throw new ServiceException(StringUtils.format("参数 {} 要求 JSON，当前值非法：{}", def.getParamKey(), value));
            }
        }
        return value;
    }

    /**
     * 生成新版本号：v + yyyyMMddHHmmss + 4 位随机后缀
     *
     * 用 dateTimeNow() 而不是 dateTime()——后者名字像日期时间，实际只返回 yyyyMMdd。
     * 加随机后缀是为了避免同一秒内对同一作用域重复变更时撞上唯一键
     * uk_pv_scope(param_key, year_id, batch_id, param_version)。
     *
     * @return 版本号（19 字符，不超过列长 24）
     */
    private String nextVersion()
    {
        return "v" + DateUtils.dateTimeNow() + UUID.randomUUID().toString().substring(0, 4);
    }

    /**
     * 参数值的审计快照：统一包成 {"value": "..."}
     *
     * 不直接传裸字符串，否则 before_json 会落成 "\"0.6\"" 这种 JSON 字符串字面量，
     * 与 def_add / def_edit 等条目落的对象结构不一致，前端要额外分支处理。
     *
     * @param value 参数值
     * @return 快照对象
     */
    private Map<String, String> valueSnapshot(String value)
    {
        Map<String, String> snapshot = new HashMap<>(2);
        snapshot.put("value", value);
        return snapshot;
    }

    /**
     * 查询指定作用域下当前生效的参数值
     *
     * @param paramKey 参数键
     * @param yearId 学年ID
     * @param batchId 批次ID
     * @return 当前生效行，不存在返回 null
     */
    private EvalParamValue findCurrent(String paramKey, long yearId, long batchId)
    {
        return paramValueMapper.selectOne(Wrappers.<EvalParamValue>lambdaQuery()
                .eq(EvalParamValue::getParamKey, paramKey)
                .eq(EvalParamValue::getYearId, yearId)
                .eq(EvalParamValue::getBatchId, batchId)
                .eq(EvalParamValue::getIsCurrent, FLAG_YES)
                .last("limit 1"));
    }

    /**
     * 统计参数键是否已被占用
     *
     * @param paramKey 参数键
     * @return 条数
     */
    private long countDefByKey(String paramKey)
    {
        return paramDefMapper.selectCount(Wrappers.<EvalParamDef>lambdaQuery()
                .eq(EvalParamDef::getParamKey, paramKey));
    }

    /**
     * 作用域ID归一化：null 一律按 0（全局/不绑定批次）处理
     *
     * @param scopeId 原始ID
     * @return 归一化后的ID
     */
    private long normalizeScopeId(Long scopeId)
    {
        return scopeId == null ? GLOBAL_ID : scopeId;
    }
}
