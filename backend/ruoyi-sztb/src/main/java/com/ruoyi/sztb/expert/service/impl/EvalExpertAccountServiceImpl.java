package com.ruoyi.sztb.expert.service.impl;

import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.ArrayList;
import java.util.Arrays;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.system.mapper.SysDeptMapper;
import com.ruoyi.system.mapper.SysRoleMapper;
import com.ruoyi.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.expert.domain.entity.EvalExpert;
import com.ruoyi.sztb.expert.domain.entity.EvalExpertAccount;
import com.ruoyi.sztb.expert.domain.vo.EvalExpertAccountVo;
import com.ruoyi.sztb.expert.mapper.EvalExpertAccountMapper;
import com.ruoyi.sztb.expert.service.IEvalExpertAccountService;
import com.ruoyi.sztb.expert.service.IEvalExpertService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import lombok.extern.slf4j.Slf4j;

/**
 * 专家账号服务实现
 *
 * @author yly
 */
@Service
@Slf4j
public class EvalExpertAccountServiceImpl implements IEvalExpertAccountService
{

    /**
     * 默认登录方式：通用密码。
     *
     * 当前走通用密码登录、不接校园统一身份认证（二期做）。
     * 实现上直接复用若依的账号密码链路，故默认 {@code password}；
     * 字典 {@code eval_login_mode} 保留 {@code sms_code} 供后续切换，不改表结构。
     */
    private static final String LOGIN_MODE_DEFAULT = "password";

    /** 账号状态：已建号 */
    private static final String STATUS_CREATED = "created";

    /** 账号状态：已启用 */
    private static final String STATUS_ENABLED = "enabled";

    /** 账号状态：已停用 */
    private static final String STATUS_DISABLED = "disabled";

    /** 账号状态：已过期 */
    private static final String STATUS_EXPIRED = "expired";

    /** 登录名列长度上限 */
    private static final int LOGIN_NAME_MAX_LENGTH = 64;

    /** 批量创建一次提交的行数上限（防误传超大数组） */
    private static final int BATCH_MAX_SIZE = 200;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_ACCOUNT = "eval_expert_account";

    /** 专家角色 role_key（sys_role.role_key），初始化 SQL 预置 */
    private static final String EXPERT_ROLE_KEY = "review_expert";

    /**
     * 专家落位部门名（sys_dept.dept_name）。
     *
     * 2026-10-05 部门树清理口径：专家 sys_user 统一挂「专家库」部门，
     * 预置见 sql/2026-10-05-dept-tree-cleanup.sql。按名称解析而非写死
     * dept_id，换库重建后自增 id 可能漂移。
     */
    private static final String EXPERT_DEPT_NAME = "专家库";

    /** 专家账号初始密码（BCrypt 加密落 sys_user；首次登录后可自行修改） */
    private static final String INITIAL_PASSWORD = "Expert@2026";

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Autowired
    private SysDeptMapper sysDeptMapper;

    @Autowired
    private EvalExpertAccountMapper accountMapper;

    @Autowired
    private IEvalExpertService evalExpertService;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    public List<EvalExpertAccount> selectAccountList(EvalExpertAccount query)
    {
        EvalExpertAccount condition = query == null ? new EvalExpertAccount() : query;
        return accountMapper.selectList(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(condition.getExpertId() != null, EvalExpertAccount::getExpertId, condition.getExpertId())
                .eq(condition.getBatchId() != null, EvalExpertAccount::getBatchId, condition.getBatchId())
                .eq(condition.getUserId() != null, EvalExpertAccount::getUserId, condition.getUserId())
                .eq(StringUtils.isNotEmpty(condition.getAccountStatus()), EvalExpertAccount::getAccountStatus,
                        condition.getAccountStatus())
                .eq(StringUtils.isNotEmpty(condition.getLoginMode()), EvalExpertAccount::getLoginMode,
                        condition.getLoginMode())
                .like(StringUtils.isNotEmpty(condition.getLoginName()), EvalExpertAccount::getLoginName,
                        condition.getLoginName())
                .orderByDesc(EvalExpertAccount::getId));
    }

    @Override
    public EvalExpertAccount selectAccountById(Long id)
    {
        if (id == null)
        {
            return null;
        }
        return accountMapper.selectById(id);
    }

    @Override
    public void fillDisplayNames(List<EvalExpertAccountVo> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return;
        }
        Set<Long> expertIds = new HashSet<>();
        Set<Long> batchIds = new HashSet<>();
        for (EvalExpertAccountVo row : rows)
        {
            if (row.getExpertId() != null)
            {
                expertIds.add(row.getExpertId());
            }
            if (row.getBatchId() != null)
            {
                batchIds.add(row.getBatchId());
            }
        }
        // 两次批量查询覆盖整页，与行数无关；不做逐行查询
        Map<Long, String> expertNames = orgNameService.expertNames(expertIds);
        Map<Long, String> batchNames = orgNameService.batchNames(batchIds);
        for (EvalExpertAccountVo row : rows)
        {
            row.setExpertName(expertNames.get(row.getExpertId()));
            row.setBatchName(batchNames.get(row.getBatchId()));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertAccount(EvalExpertAccount account)
    {
        normalizeAndValidate(account);
        checkBatchExists(account.getBatchId());
        if (countByBatchAndLogin(account.getBatchId(), account.getLoginName(), null) > 0)
        {
            throw new ServiceException(StringUtils.format("该批次内登录名已被占用：{}", account.getLoginName()));
        }
        if (countByBatchAndExpert(account.getBatchId(), account.getExpertId(), null) > 0)
        {
            throw new ServiceException("该专家在本批次已有账号，一名专家一个批次只能建一个账号");
        }
        account.setId(null);
        if (StringUtils.isEmpty(account.getLoginMode()))
        {
            account.setLoginMode(LOGIN_MODE_DEFAULT);
        }
        if (StringUtils.isEmpty(account.getAccountStatus()))
        {
            account.setAccountStatus(STATUS_CREATED);
        }
        applyStatusTimestamps(account, null);

        int rows = accountMapper.insert(account);
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ACCOUNT_ADD,
                BIZ_TYPE_ACCOUNT, account.getId(), buildBizCode(account), null, account, false);
        // 专家登录链路：同步创建若依用户并回填 user_id（登录名=loginName，初始密码 Expert@2026）
        Long userId = createAndBindSysUser(account);
        account.setUserId(userId);
        accountMapper.updateById(account);
        // userId 已回填，按名下账号行实际状态同步登录开关：
        // 复用分支命中的 sys_user 可能因上次停用/过期被关了登录，不恢复会导致重建号永远登不上（09-19 P0-6）
        syncLinkedSysUserState(userId);
        log.info("专家账号已创建：id={}, expertId={}, batchId={}, loginName={}, userId={}", account.getId(),
                account.getExpertId(), account.getBatchId(), account.getLoginName(), userId);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int insertAccountBatch(List<EvalExpertAccount> accounts)
    {
        if (accounts == null || accounts.isEmpty())
        {
            throw new ServiceException("批量创建清单不能为空");
        }
        if (accounts.size() > BATCH_MAX_SIZE)
        {
            throw new ServiceException(StringUtils.format("一次最多创建 {} 个账号，请分批提交", BATCH_MAX_SIZE));
        }

        // ① 逐条字段级校验（专家存在性、登录名长度、字典值、启用/失效时间先后）
        //    先一次查库预取本批涉及的专家 ID 与两类字典值，循环内只做内存比对，避免 N+1
        Set<Long> expertIdsInRequest = new HashSet<Long>();
        for (EvalExpertAccount current : accounts)
        {
            if (current != null && current.getExpertId() != null)
            {
                expertIdsInRequest.add(current.getExpertId());
            }
        }
        Set<Long> existingExpertIds = evalExpertService.selectExistingExpertIds(expertIdsInRequest);
        Set<String> loginModeValues = new HashSet<String>(sztbDictMapper.selectDictValues(SztbDictTypes.LOGIN_MODE));
        Set<String> accountStatusValues = new HashSet<String>(
                sztbDictMapper.selectDictValues(SztbDictTypes.EXPERT_ACCOUNT_STATUS));

        // 批次存在性校验放在循环外：同一请求通常只涉及一个批次，按去重后的 batchId 各查一次，避免 N+1
        Set<Long> batchIdsInRequest = new HashSet<Long>();
        for (EvalExpertAccount current : accounts)
        {
            if (current != null && current.getBatchId() != null)
            {
                batchIdsInRequest.add(current.getBatchId());
            }
        }
        for (Long batchId : batchIdsInRequest)
        {
            checkBatchExists(batchId);
        }

        for (int i = 0; i < accounts.size(); i++)
        {
            EvalExpertAccount current = accounts.get(i);
            try
            {
                normalizeAndValidate(current, existingExpertIds, loginModeValues, accountStatusValues);
            }
            catch (ServiceException e)
            {
                throw new ServiceException(rowPrefix(i, current) + e.getMessage());
            }
        }

        // ② 本次提交内部自查重（同一批里登录名重复 / 同一专家重复）
        Set<String> loginKeysInRequest = new HashSet<String>();
        Set<String> expertKeysInRequest = new HashSet<String>();
        for (int i = 0; i < accounts.size(); i++)
        {
            EvalExpertAccount current = accounts.get(i);
            if (!loginKeysInRequest.add(conflictKey(current.getBatchId(), current.getLoginName())))
            {
                throw new ServiceException(rowPrefix(i, current)
                        + StringUtils.format("本次提交中登录名重复：{}", current.getLoginName()));
            }
            if (!expertKeysInRequest.add(conflictKey(current.getBatchId(), current.getExpertId())))
            {
                throw new ServiceException(rowPrefix(i, current)
                        + "本次提交中该专家出现多次，一名专家一个批次只能建一个账号");
            }
        }

        // ③ 与库内现有记录比对：一次查库拿下涉及批次的全部账号，在内存里查重（避免逐条 N 次查询）
        Set<Long> batchIds = new HashSet<Long>();
        for (EvalExpertAccount current : accounts)
        {
            batchIds.add(current.getBatchId());
        }
        List<EvalExpertAccount> existingList = accountMapper.selectList(Wrappers.<EvalExpertAccount>lambdaQuery()
                .in(EvalExpertAccount::getBatchId, batchIds));
        Set<String> loginKeysInDb = new HashSet<String>();
        Set<String> expertKeysInDb = new HashSet<String>();
        for (EvalExpertAccount existing : existingList)
        {
            loginKeysInDb.add(conflictKey(existing.getBatchId(), existing.getLoginName()));
            expertKeysInDb.add(conflictKey(existing.getBatchId(), existing.getExpertId()));
        }
        for (int i = 0; i < accounts.size(); i++)
        {
            EvalExpertAccount current = accounts.get(i);
            if (loginKeysInDb.contains(conflictKey(current.getBatchId(), current.getLoginName())))
            {
                throw new ServiceException(rowPrefix(i, current)
                        + StringUtils.format("该批次内登录名已被占用：{}", current.getLoginName()));
            }
            if (expertKeysInDb.contains(conflictKey(current.getBatchId(), current.getExpertId())))
            {
                throw new ServiceException(rowPrefix(i, current) + "该专家在本批次已有账号，一名专家一个批次只能建一个账号");
            }
        }

        // ④ 校验全过 → 逐条落库 + 逐条写审计
        int created = 0;
        for (EvalExpertAccount account : accounts)
        {
            account.setId(null);
            if (StringUtils.isEmpty(account.getLoginMode()))
            {
                account.setLoginMode(LOGIN_MODE_DEFAULT);
            }
            if (StringUtils.isEmpty(account.getAccountStatus()))
            {
                account.setAccountStatus(STATUS_CREATED);
            }
            applyStatusTimestamps(account, null);

            accountMapper.insert(account);
            bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ACCOUNT_ADD,
                    BIZ_TYPE_ACCOUNT, account.getId(), buildBizCode(account), null, account, false);
            // 专家登录链路：同步创建若依用户并回填 user_id
            Long userId = createAndBindSysUser(account);
            account.setUserId(userId);
            accountMapper.updateById(account);
            // userId 已回填后同步登录开关（含复用 sys_user 的恢复，同单条路径）
            syncLinkedSysUserState(userId);
            created++;
        }
        log.info("专家账号批量创建完成：涉及批次={}, 共创建 {} 个", batchIds, created);
        return created;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int updateAccount(EvalExpertAccount account)
    {
        if (account == null || account.getId() == null)
        {
            throw new ServiceException("账号ID不能为空");
        }
        EvalExpertAccount existing = selectAccountById(account.getId());
        if (existing == null)
        {
            throw new ServiceException("专家账号不存在");
        }
        // 部分更新：把校验必需字段按原值补齐后再校验
        if (account.getExpertId() == null)
        {
            account.setExpertId(existing.getExpertId());
        }
        if (account.getBatchId() == null)
        {
            account.setBatchId(existing.getBatchId());
        }
        if (StringUtils.isEmpty(account.getLoginName()))
        {
            account.setLoginName(existing.getLoginName());
        }
        if (StringUtils.isEmpty(account.getLoginMode()))
        {
            account.setLoginMode(existing.getLoginMode());
        }
        if (account.getEnableAt() == null)
        {
            account.setEnableAt(existing.getEnableAt());
        }
        if (account.getExpireAt() == null)
        {
            account.setExpireAt(existing.getExpireAt());
        }
        // 账号归属（专家/批次）建号后不允许转移：user_id 绑定的是建号时的专家登录号，
        // 改 expertId 会让原登录人被识别成别的专家（身份错乱），改 batchId 会让
        // 「批次内唯一」语义漂移。确需转移请删除后重新建号。
        if (!account.getExpertId().equals(existing.getExpertId())
                || !account.getBatchId().equals(existing.getBatchId()))
        {
            throw new ServiceException("账号归属的专家与批次不允许修改，如需转移请删除后重新建号");
        }
        normalizeAndValidate(account);

        if (countByBatchAndLogin(account.getBatchId(), account.getLoginName(), account.getId()) > 0)
        {
            throw new ServiceException(StringUtils.format("该批次内登录名已被占用：{}", account.getLoginName()));
        }
        if (countByBatchAndExpert(account.getBatchId(), account.getExpertId(), account.getId()) > 0)
        {
            throw new ServiceException("该专家在本批次已有账号，一名专家一个批次只能建一个账号");
        }
        applyStatusTimestamps(account, existing);

        // 状态发生变更时，先用「预期状态」条件流转抢占，避免并发启停双写：
        // 两个人都读到 enabled 再各自改成 disabled/expired，会留下两条留痕且时间戳被覆盖。
        // 状态没变（只改登录名/有效期等）时不需要抢占，仍走普通更新，避免通用编辑被误伤。
        String expectStatus = existing.getAccountStatus();
        String nextStatus = account.getAccountStatus();
        boolean statusChanged = StringUtils.isNotEmpty(nextStatus) && !nextStatus.equals(expectStatus);
        if (statusChanged)
        {
            int preempted = accountMapper.updateStatusIfMatch(account.getId(), nextStatus, expectStatus,
                    account.getEnableAt(), account.getDisabledAt());
            if (preempted == 0)
            {
                throw new ServiceException("账号状态已被他人变更，请刷新后重试");
            }
            // 状态与时间戳已由条件更新写入，后续普通更新不再重复处理
            account.setAccountStatus(null);
            account.setEnableAt(null);
            account.setDisabledAt(null);
            // P0-6（09-19 审查）：手动停用/启用必须联动登录开关，否则账号表显示已停用、专家照常登录。
            // 此处账号行已按新状态落库，按名下实际状态双向同步即可
            syncLinkedSysUserState(existing.getUserId());
        }

        // 登录名变更同步若依用户（P0-6：不同步的话改名后专家仍只能用旧号登录）
        if (!account.getLoginName().equals(existing.getLoginName()))
        {
            renameLinkedSysUser(existing.getUserId(), existing.getLoginName(), account.getLoginName());
        }

        int rows = accountMapper.updateById(account);
        EvalExpertAccount updated = selectAccountById(account.getId());
        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ACCOUNT_EDIT,
                BIZ_TYPE_ACCOUNT, account.getId(), buildBizCode(updated), existing, updated, false);
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteAccountById(Long id)
    {
        EvalExpertAccount existing = selectAccountById(id);
        if (existing == null)
        {
            throw new ServiceException("专家账号不存在");
        }
        int rows = accountMapper.deleteById(id);
        // 联动登录开关：行已删除，若名下无其他活跃账号则停用登录
        syncLinkedSysUserState(existing.getUserId());

        bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ACCOUNT_DELETE,
                BIZ_TYPE_ACCOUNT, id, buildBizCode(existing), existing, null, false);
        log.info("专家账号已删除：id={}, loginName={}", id, existing.getLoginName());
        return rows;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int expireOverdueAccounts()
    {
        Date now = DateUtils.getNowDate();
        List<EvalExpertAccount> overdueList = accountMapper.selectOverdue(now);
        if (overdueList == null || overdueList.isEmpty())
        {
            log.info("专家账号到期扫描完成：无需处理");
            return 0;
        }
        int handled = 0;
        for (EvalExpertAccount account : overdueList)
        {
            EvalExpertAccount update = new EvalExpertAccount();
            update.setId(account.getId());
            update.setAccountStatus(STATUS_EXPIRED);
            update.setDisabledAt(now);
            accountMapper.updateById(update);
            // 联动登录开关：先把行置为 expired 再同步，名下无其他活跃账号则停用登录
            syncLinkedSysUserState(account.getUserId());
            handled++;

            bizAuditService.recordChange(SztbAuditModule.REVIEW, SztbAuditAction.EXPERT_ACCOUNT_EXPIRE,
                    BIZ_TYPE_ACCOUNT, account.getId(), buildBizCode(account), account, null, false);
        }
        log.info("专家账号到期扫描完成：共停用 {} 个账号", handled);
        return handled;
    }

    // ==================== 内部方法 ====================

    /**
     * 归一化并校验账号记录
     *
     * @param account 账号记录
     */
    private void normalizeAndValidate(EvalExpertAccount account)
    {
        normalizeAndValidate(account, null, null, null);
    }

    /**
     * 校验批次真实存在（2026-09-26 补：A 线批次模块已上线，eval_batch 已有数据）
     *
     * 单条路径逐条查；批量路径由调用方按去重后的 batchId 在循环外统一校验（防 N+1）。
     * 修改接口无需调用：batchId 建号后不允许转移，归属校验已挡住。
     *
     * @param batchId 批次ID
     */
    private void checkBatchExists(Long batchId)
    {
        if (accountMapper.countBatchById(batchId) == 0)
        {
            throw new ServiceException(StringUtils.format("评审批次不存在：batchId={}", batchId));
        }
    }

    /**
     * 账号字段级校验
     *
     * 批量场景由调用方预取校验数据后传入，循环内不再查库（避免 N+1）；
     * 单条场景传 null，退化为逐条查库。
     *
     * @param account 待校验账号
     * @param existingExpertIds 预取的"存在的专家 ID"集合，null 表示未预取
     * @param loginModeValues 预取的登录方式字典值集合，null 表示未预取
     * @param accountStatusValues 预取的账号状态字典值集合，null 表示未预取
     */
    private void normalizeAndValidate(EvalExpertAccount account, Set<Long> existingExpertIds,
            Set<String> loginModeValues, Set<String> accountStatusValues)
    {
        if (account == null)
        {
            throw new ServiceException("专家账号不能为空");
        }
        if (account.getExpertId() == null)
        {
            throw new ServiceException("专家ID不能为空");
        }
        boolean expertExists = existingExpertIds != null
                ? existingExpertIds.contains(account.getExpertId())
                : evalExpertService.selectExpertById(account.getExpertId()) != null;
        if (!expertExists)
        {
            throw new ServiceException("专家不存在或已删除，无法创建账号");
        }
        if (account.getBatchId() == null)
        {
            throw new ServiceException("评审批次ID不能为空");
        }
        if (StringUtils.isEmpty(account.getLoginName()))
        {
            throw new ServiceException("登录名不能为空");
        }
        if (account.getLoginName().length() > LOGIN_NAME_MAX_LENGTH)
        {
            throw new ServiceException(StringUtils.format("登录名长度不能超过 {} 个字符", LOGIN_NAME_MAX_LENGTH));
        }
        if (StringUtils.isNotEmpty(account.getLoginMode())
                && !dictValueExists(loginModeValues, SztbDictTypes.LOGIN_MODE, account.getLoginMode()))
        {
            throw new ServiceException(StringUtils.format("登录方式非法：{}", account.getLoginMode()));
        }
        if (StringUtils.isNotEmpty(account.getAccountStatus())
                && !dictValueExists(accountStatusValues, SztbDictTypes.EXPERT_ACCOUNT_STATUS,
                        account.getAccountStatus()))
        {
            throw new ServiceException(StringUtils.format("账号状态非法：{}", account.getAccountStatus()));
        }
        if (account.getEnableAt() != null && account.getExpireAt() != null
                && account.getEnableAt().after(account.getExpireAt()))
        {
            throw new ServiceException("启用时间不能晚于失效时间");
        }
    }

    /**
     * 字典值合法性判定：有预取集合走内存比对，否则单条查库
     *
     * @param prefetchedValues 预取的字典值集合，null 表示未预取
     * @param dictType 字典类型
     * @param dictValue 待校验的字典值
     * @return 合法返回 true
     */
    private boolean dictValueExists(Set<String> prefetchedValues, String dictType, String dictValue)
    {
        if (prefetchedValues != null)
        {
            return prefetchedValues.contains(dictValue);
        }
        return sztbDictMapper.existsDictValue(dictType, dictValue) != null;
    }

    /**
     * 按状态维护时间戳：变为 enabled 补 enable_at，变为 disabled/expired 补 disabled_at
     *
     * @param account 待写入的账号
     * @param existing 库中现有记录（新增时传 null）
     */
    private void applyStatusTimestamps(EvalExpertAccount account, EvalExpertAccount existing)
    {
        String target = account.getAccountStatus();
        if (StringUtils.isEmpty(target))
        {
            return;
        }
        Date now = DateUtils.getNowDate();
        if (STATUS_ENABLED.equals(target) && account.getEnableAt() == null
                && (existing == null || existing.getEnableAt() == null))
        {
            account.setEnableAt(now);
        }
        if ((STATUS_DISABLED.equals(target) || STATUS_EXPIRED.equals(target)) && account.getDisabledAt() == null
                && (existing == null || existing.getDisabledAt() == null))
        {
            account.setDisabledAt(now);
        }
    }

    /**
     * 统计同批次内登录名是否已被占用
     *
     * @param batchId 批次ID
     * @param loginName 登录名
     * @param excludeId 需排除的账号ID（修改时传自身，新增传 null）
     * @return 条数
     */
    private long countByBatchAndLogin(Long batchId, String loginName, Long excludeId)
    {
        return accountMapper.selectCount(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(EvalExpertAccount::getBatchId, batchId)
                .eq(EvalExpertAccount::getLoginName, loginName)
                .ne(excludeId != null, EvalExpertAccount::getId, excludeId));
    }

    /**
     * 统计同批次内该专家是否已有账号
     *
     * @param batchId 批次ID
     * @param expertId 专家ID
     * @param excludeId 需排除的账号ID（修改时传自身，新增传 null）
     * @return 条数
     */
    private long countByBatchAndExpert(Long batchId, Long expertId, Long excludeId)
    {
        return accountMapper.selectCount(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(EvalExpertAccount::getBatchId, batchId)
                .eq(EvalExpertAccount::getExpertId, expertId)
                .ne(excludeId != null, EvalExpertAccount::getId, excludeId));
    }

    /**
     * 拼接审计用的可读业务编码
     *
     * @param account 账号记录
     * @return 形如 batch=1/login=13800000000
     */
    private String buildBizCode(EvalExpertAccount account)
    {
        if (account == null)
        {
            return null;
        }
        return StringUtils.format("batch={}/login={}", account.getBatchId(), account.getLoginName());
    }

    /**
     * 唯一性比对用的组合键（批次 + 登录名 / 批次 + 专家）
     *
     * @param batchId 批次ID
     * @param value 登录名或专家ID
     * @return 形如 1|13800000000
     */
    private static String conflictKey(Long batchId, Object value)
    {
        return batchId + "|" + value;
    }

    /**
     * 批量创建时的行号前缀，便于一次定位到出错的那一条
     *
     * @param index 下标（从 0 开始）
     * @param account 该行数据
     * @return 形如 第 3 条（专家ID=7, 登录名=13800000000）：
     */
    private static String rowPrefix(int index, EvalExpertAccount account)
    {
        return StringUtils.format("第 {} 条（专家ID={}, 登录名={}）：", index + 1,
                account == null || account.getExpertId() == null ? "空" : account.getExpertId().toString(),
                account == null || StringUtils.isEmpty(account.getLoginName()) ? "空" : account.getLoginName());
    }
    // ==================== 专家登录链路（方案 A：绑定若依 sys_user） ====================

    /**
     * 专家改登录名时同步若依用户的 user_name（09-19 P0-6：不同步则新号形同虚设）。
     *
     * <p>实现细节：若依 {@code updateUser} 是全字段更新且会**先删后插**角色/岗位关联，
     * 必须先查回完整用户、把已有角色映射回 roleIds 再提交，否则专家角色会被清空；
     * 目标登录名若已被其他系统用户占用则拒绝（账号表内的批次内查重盖不住 sys_user 全局唯一）。
     *
     * @param userId 若依用户ID，可空（历史数据可能未绑定）
     * @param oldName 原登录名
     * @param newName 新登录名
     */
    private void renameLinkedSysUser(Long userId, String oldName, String newName)
    {
        if (userId == null)
        {
            return;
        }
        SysUser conflict = sysUserService.selectUserByUserName(newName);
        if (conflict != null && !conflict.getUserId().equals(userId))
        {
            throw new ServiceException(StringUtils.format("登录名 {} 已被其他系统用户占用，不能修改", newName));
        }
        SysUser su = sysUserService.selectUserByUserName(oldName);
        if (su == null || !su.getUserId().equals(userId))
        {
            // 账号行未绑定用户或绑定关系异常，交由登录链路兜底，这里不改
            log.warn("专家账号改名未同步 sys_user：userId={}, oldName={}, newName={}", userId, oldName, newName);
            return;
        }
        Long[] roleIds = su.getRoles() == null ? new Long[0]
                : su.getRoles().stream().map(SysRole::getRoleId).toArray(Long[]::new);
        su.setUserName(newName);
        su.setRoleIds(roleIds);
        sysUserService.updateUser(su);
        log.info("专家登录名已同步修改：userId={}, {} -> {}", userId, oldName, newName);
    }

    /**
     * 为专家账号创建并绑定若依登录用户（设计意图：实体 userId 注释「批量建号后回填」）。
     *
     * <p>幂等：若 loginName 已存在对应 sys_user，直接复用其 userId 回填，不重复创建。
     * 角色：绑定 role_key = review_expert 的角色（初始化 SQL 预置）。
     *
     * @param account 专家账号（需已含 loginName/expertId）
     * @return 回填后的若依 userId
     */
    private Long createAndBindSysUser(EvalExpertAccount account)
    {
        SysUser exist = sysUserService.selectUserByUserName(account.getLoginName());
        if (exist != null)
        {
            // 防身份二义：该登录名若已绑定到**其他专家**的账号行，复用同一 sys_user 会让
            // selectExpertIdByUserId（按 user_id 反查）无法区分两位专家，造成数据串号。
            // 典型场景：同一手机号的专家跨批次重复建号（uk_ea_batch_login 只限批次内唯一）。
            Long otherBound = accountMapper.selectCount(Wrappers.<EvalExpertAccount>lambdaQuery()
                    .eq(EvalExpertAccount::getLoginName, account.getLoginName())
                    .ne(account.getExpertId() == null, EvalExpertAccount::getExpertId, account.getExpertId()));
            if (otherBound != null && otherBound > 0)
            {
                throw new ServiceException(StringUtils.format(
                        "登录名 {} 已绑定其他专家档案，不能复用建号（同一专家跨批次请沿用同一登录名）",
                        account.getLoginName()));
            }
            return exist.getUserId();
        }
        EvalExpert expert = evalExpertService.selectExpertById(account.getExpertId());
        SysUser user = new SysUser();
        user.setUserName(account.getLoginName());
        user.setNickName(expert == null ? account.getLoginName() : expert.getExpertName());
        user.setPassword(SecurityUtils.encryptPassword(INITIAL_PASSWORD));
        user.setStatus("0");
        user.setRemark("专家评审账号（批次 " + account.getBatchId() + "）");
        SysRole roleQuery = new SysRole();
        roleQuery.setRoleKey(EXPERT_ROLE_KEY);
        SysRole role = sysRoleMapper.selectRoleList(roleQuery).stream()
                // selectRoleList 的 roleKey 是 like 模糊匹配（%expert% 会同时命中 review_expert），必须精确过滤
                .filter(r -> EXPERT_ROLE_KEY.equals(r.getRoleKey()))
                .findFirst().orElseThrow(() -> new ServiceException(
                        StringUtils.format("专家角色未初始化（sys_role.role_key={}），请先执行角色初始化 SQL", EXPERT_ROLE_KEY)));
        user.setRoleIds(new Long[] { role.getRoleId() });
        user.setDeptId(resolveExpertDeptId());
        sysUserService.insertUser(user);
        log.info("专家登录用户已创建：userName={}, userId={}, roleId={}", user.getUserName(), user.getUserId(), role.getRoleId());
        return user.getUserId();
    }

    /**
     * 解析专家落位部门（「专家库」）的 dept_id。
     *
     * <p>此前建号不设部门，专家 sys_user 的 dept_id 为 NULL，在部门树/用户管理里
     * 无处安放（2026-10-05 口径统一为挂「专家库」）。按部门名精确解析而非写死
     * dept_id：换库重建后自增 id 可能漂移，部门名是人工口径、更稳。
     * 查不到时返回 null 并告警——部门只是展示归属，不阻断建号主流程。
     *
     * @return 部门ID；「专家库」部门不存在时为 null（账号照常创建）
     */
    private Long resolveExpertDeptId()
    {
        SysDept query = new SysDept();
        query.setDeptName(EXPERT_DEPT_NAME);
        return sysDeptMapper.selectDeptList(query).stream()
                // selectDeptList 的 deptName 是 like 匹配，须按名称精确复核
                .filter(d -> EXPERT_DEPT_NAME.equals(d.getDeptName()))
                .map(SysDept::getDeptId)
                .findFirst()
                .orElseGet(() -> {
                    log.warn("部门「{}」不存在，专家账号暂不挂部门（请执行 sql/2026-10-05-dept-tree-cleanup.sql 预置）", EXPERT_DEPT_NAME);
                    return null;
                });
    }

    /**
     * 按名下账号行的实际状态同步若依登录开关（status='0' 可登录 / '1' 拒绝）。
     *
     * <p>双向同步而非单向停用（09-19 P0-6 补齐）：同一登录名会被同一专家跨批次复用
     * （{@link #createAndBindSysUser} 幂等），而账号行是批次级的——批次一已停用、
     * 批次二还在 created/enabled 时，无脑停 sys_user 会误伤批次二登录。
     * 故统一以「该登录名下是否还有可登录（created/enabled）账号行」为准：
     * 有 → 恢复登录，没有 → 停用登录。调用点必须在账号行落库/删除**之后**，
     * 否则统计不到本行的新状态。
     *
     * @param userId 若依用户ID，可空（历史数据可能未绑定，直接跳过）
     */
    private void syncLinkedSysUserState(Long userId)
    {
        if (userId == null)
        {
            return;
        }
        long activeCount = accountMapper.selectCount(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(EvalExpertAccount::getUserId, userId)
                .in(EvalExpertAccount::getAccountStatus, STATUS_CREATED, STATUS_ENABLED));
        SysUser su = new SysUser();
        su.setUserId(userId);
        su.setStatus(activeCount > 0 ? "0" : "1");
        sysUserService.updateUserStatus(su);
        log.info("专家账号登录开关已同步：userId={}, activeAccounts={}, sysUserStatus={}",
                userId, activeCount, su.getStatus());
    }

    @Override
    public Long selectExpertIdByUserId(Long userId)
    {
        if (userId == null)
        {
            return null;
        }
        EvalExpertAccount account = accountMapper.selectOne(Wrappers.<EvalExpertAccount>lambdaQuery()
                .eq(EvalExpertAccount::getUserId, userId)
                .last("limit 1"));
        return account == null ? null : account.getExpertId();
    }
}