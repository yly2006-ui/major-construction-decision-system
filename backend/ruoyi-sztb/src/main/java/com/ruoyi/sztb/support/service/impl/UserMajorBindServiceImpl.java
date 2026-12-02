package com.ruoyi.sztb.support.service.impl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.SysUserRole;
import com.ruoyi.system.mapper.SysRoleMapper;
import com.ruoyi.system.mapper.SysUserRoleMapper;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.domain.entity.SysUserExt;
import com.ruoyi.sztb.support.domain.vo.UserMajorBindVo;
import com.ruoyi.sztb.support.mapper.SysUserDeptMapper;
import com.ruoyi.sztb.support.mapper.SysUserExtMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.support.service.IUserMajorBindService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 账号绑定专业服务实现
 *
 * <p><b>写 sys_user_ext 的五条纪律</b>（前四条来自 2026-09-29 的实测核查，
 * 见 docs/module/PROF-LEADER-BINDING-BRIEF.md）：
 *
 * <ol>
 *   <li><b>必须写 major_id</b>。判权读的是 {@code major_id} / {@code college_id}，
 *       不读 {@code user_type}——只写 {@code user_type='prof'} 等于没绑，账号照样全校可见。</li>
 *   <li><b>不是无脑 upsert</b>。库里已有 {@code user_type='expert'} 且带
 *       {@code expert_id} / {@code bind_batch_id} 的行（评审专家 204~209），
 *       覆盖会断掉专家线且不可逆，故非 prof 身份一律拒绝。</li>
 *   <li><b>college_id 由专业反推</b>。它是冗余副本、不参与判权，但
 *       「{@code college_id} 必须等于该专业在 {@code org_major.college_id}」这条一致性规则
 *       库上无外键、无 CHECK、无触发器，全仓没有任何东西在兜底——只能由这里保证，
 *       所以不接受前端传入。<b>且不止建成那一刻</b>：专业日后被改到别院时，
 *       这份副本靠 {@link #syncMajorCollege} 整批跟上（模块 01 改专业时调用），
 *       否则「用户与角色总览页」会一直显示负责人还在原学院。</li>
 *   <li><b>不解绑</b>。置 null 是提权见接口注释。</li>
 *   <li><b>角色与绑定同事务</b>。危险状态是「有 {@code major_leader} 角色 + {@code major_id} 为空」，
 *       本类把它绑成一个原子动作，让这条路径不可能产出该状态。
 *       先例：{@code EvalExpertAccountServiceImpl#createAndBindSysUser}（建号同时授 review_expert）。</li>
 * </ol>
 *
 * @author ocy
 */
@Service
@Slf4j
public class UserMajorBindServiceImpl implements IUserMajorBindService
{
    /** 业务身份：专业负责人（字典 eval_user_type） */
    private static final String USER_TYPE_PROF = "prof";

    /**
     * 业务身份：无业务身份（{@code sys_user_ext.user_type} 的建表默认值）
     *
     * <p>该列 {@code VARCHAR(24) NOT NULL DEFAULT 'staff'}，没有 null 这种状态；
     * 「无身份」在库里的表示就是 {@code 'staff'}（或历史行为空）。
     * 学院侧解绑（2026-10-11）即回落本值，所以本类必须也把它当「无身份」放行，
     * 否则「解绑学院 → 改绑专业」会被自己的护栏挡住。见
     * {@code UserCollegeBindServiceImpl#USER_TYPE_STAFF}。
     */
    private static final String USER_TYPE_STAFF = "staff";

    /** 账号来源：人工绑定（字典无对应项，与 batch_auto 相对） */
    private static final String ACCOUNT_SOURCE_MANUAL = "manual";

    /** 专业负责人角色 role_key（sys_role.role_key） */
    private static final String MAJOR_LEADER_ROLE_KEY = "major_leader";

    /** org_major.del_flag：存在 */
    private static final String DEL_FLAG_NORMAL = "0";

    /**
     * sys_user.del_flag：存在
     *
     * <p>必须自己判：{@code ISysUserService#selectUserById} 的 SQL 只有 {@code where user_id = ?}，
     * <b>不过滤 del_flag</b>（ruoyi-system 的 SysUserMapper.xml），软删用户照样查得出来。
     */
    private static final String SYS_USER_DEL_FLAG_EXIST = "0";

    /** sys_user.status：正常 */
    private static final String SYS_USER_STATUS_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_USER_EXT = "sys_user_ext";

    /** 业务身份的中文名，仅用于拼「不能改绑」的错误信息（字典 eval_user_type） */
    private static final Map<String, String> USER_TYPE_LABELS = new HashMap<String, String>();

    static
    {
        USER_TYPE_LABELS.put("leader", "校领导");
        USER_TYPE_LABELS.put("office", "教务处");
        USER_TYPE_LABELS.put("college_admin", "学院管理员");
        USER_TYPE_LABELS.put("prof", "专业负责人");
        USER_TYPE_LABELS.put("expert", "评审专家");
    }

    @Autowired
    private SysUserExtMapper sysUserExtMapper;

    /** 若依「归属部门」定向更新：专业换学院时按专业批量搬，见 {@link #syncMajorCollege} */
    @Autowired
    private SysUserDeptMapper sysUserDeptMapper;

    @Autowired
    private OrgMajorMapper orgMajorMapper;

    /** 学院映射部门（org_college.dept_id）的反查，只在专业换学院联动部门时用 */
    @Autowired
    private OrgCollegeMapper orgCollegeMapper;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private SysRoleMapper sysRoleMapper;

    @Autowired
    private SysUserRoleMapper sysUserRoleMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private IOrgNameService orgNameService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserMajorBindVo bindMajor(Long userId, Long majorId)
    {
        SysUser user = requireActiveUser(userId);
        OrgMajor major = requireActiveMajor(majorId);
        // 反推学院：college_id 在 org_major 是 NOT NULL，单查一次专业即可拿到，不必再查学院表
        Long collegeId = major.getCollegeId();

        SysUserExt existing = sysUserExtMapper.selectById(userId);
        boolean firstBind = existing == null;
        boolean bound = firstBind ? insertBind(userId, majorId, collegeId) : updateBind(existing, userId, majorId, collegeId);
        boolean roleGranted = ensureMajorLeaderRole(user);

        // 什么都没动就不记审计：本仓对纯噪声日志是有意识的（见 SztbAuditAction 模块 04 那段注释）。
        // 「不动」只可能是重复绑同一专业且角色本就在——那是一次幂等重放，不是一次变更。
        if (bound || roleGranted)
        {
            // 写完重读再进审计：patch 对象只带变更字段，直接当 after 传会把没动的列记成 null
            SysUserExt after = sysUserExtMapper.selectById(userId);
            bizAuditService.recordChange(SztbAuditModule.AUTH, SztbAuditAction.USER_MAJOR_BIND,
                    BIZ_TYPE_USER_EXT, userId, buildBizCode(user, major), existing, after, false);
        }
        else
        {
            log.info("绑定专业为幂等重放，未产生变更：userId={}, majorId={}", userId, majorId);
        }

        log.info("账号绑定专业完成：userId={}, userName={}, majorId={}, majorName={}, collegeId={}, "
                        + "首绑={}, 新授角色={}", userId, user.getUserName(), majorId, major.getMajorName(),
                collegeId, firstBind, roleGranted);
        return buildVo(user, major, collegeId, firstBind);
    }

    // ==================== 专业换学院的联动 ====================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int syncMajorCollege(Long majorId, Long oldCollegeId, Long newCollegeId)
    {
        if (majorId == null || newCollegeId == null || newCollegeId.equals(oldCollegeId))
        {
            // 专业没换学院（或换成了 null —— org_major.college_id 是 NOT NULL，路上不该出现）
            return 0;
        }

        // ① 业务侧：college_id 这份「由专业反推」的副本整批跟上。不跟的话没人会报错，
        //    唯一的暴露点是用户与角色总览页的 JOIN 一直显示旧学院（见接口注释）。
        //    ★ 条件里必须带 isNull：`college_id <> ?` 在 SQL 三值逻辑下匹配不到 NULL，
        //    漏掉的话「副本本来就是空的」那种脏行永远补不上 —— 正是本次要修的一类。
        //    ★ 走 UpdateWrapper 而非 updateById：后者是 NOT_NULL 策略，且这里要按 major_id 批量。
        //    不写 update_by/update_time：与解绑学院那处同口径，这是派生副作用的批量修正，
        //    不往每一行上盖「谁最后一次改了这个账号」。
        int extChanged = sysUserExtMapper.update(null, Wrappers.<SysUserExt>lambdaUpdate()
                .set(SysUserExt::getCollegeId, newCollegeId)
                .eq(SysUserExt::getMajorId, majorId)
                .and(w -> w.ne(SysUserExt::getCollegeId, newCollegeId)
                        .or().isNull(SysUserExt::getCollegeId)));

        // ② 若依侧：部门只在「当前部门 = 原学院映射部门」时才搬，护栏见方法注释
        int deptMoved = moveDeptToNewCollege(majorId, oldCollegeId, newCollegeId);

        // 两处都为 0 —— 该专业名下本来就没有绑定账号，或都已是对的。正常情况，不记 warn
        log.info("专业换学院联动完成：majorId={}, collegeId={} → {}, 业务绑定改 {} 行, 归属部门搬 {} 行",
                majorId, oldCollegeId, newCollegeId, extChanged, deptMoved);
        return extChanged;
    }

    /**
     * 把该专业名下「部门正落在原学院映射部门上」的账号，一起搬到新学院的映射部门
     *
     * <p><b>为什么不无条件搬</b>：护栏与 {@code UserCollegeBindServiceImpl#restoreDeptToRoot}
     * 同款（那边是解绑时还原到根节点，这里是改学院时跟到新学院）：账号的部门若已被改成别处
     * （换岗、人工调整），那是别处的信息，不该被一次专业改学院冲掉。判据与写入在同一条
     * SQL 里求值（见 {@code SysUserDeptMapper#updateDeptByMajor}），不留竞态窗口。
     *
     * <p><b>任一侧学院没有映射部门就不搬</b>：{@code org_college.dept_id} 可空，
     * 没有目标部门时硬搬只能把部门写成 null 或别人的部门。学院即使已逻辑删除也照查映射值
     * —— 只依赖 {@code dept_id} 这个映射，与学院是否存活无关（同 restoreDeptToRoot）。
     *
     * @param majorId      专业ID
     * @param oldCollegeId 变更前的学院ID
     * @param newCollegeId 变更后的学院ID
     * @return 实际搬动的账号行数
     */
    private int moveDeptToNewCollege(Long majorId, Long oldCollegeId, Long newCollegeId)
    {
        Long oldDeptId = collegeDeptId(oldCollegeId);
        Long newDeptId = collegeDeptId(newCollegeId);
        if (oldDeptId == null || newDeptId == null)
        {
            log.info("专业换学院不联动归属部门：学院未映射部门（majorId={}, 原学院部门={}, 新学院部门={}）",
                    majorId, oldDeptId, newDeptId);
            return 0;
        }
        if (oldDeptId.equals(newDeptId))
        {
            // 两个学院映射到同一个部门（库里真有：college 1 与已删的 college 5 都是 200）。
            // 搬与不搬结果一样，跳过以免白刷一批 update_time
            return 0;
        }
        return sysUserDeptMapper.updateDeptByMajor(majorId, oldDeptId, newDeptId);
    }

    /**
     * 取学院映射的若依部门（只读映射值，不带 del_flag 过滤，见 {@link #moveDeptToNewCollege}）
     *
     * @param collegeId 学院ID，可为 null
     * @return 映射部门ID；学院不存在或未映射部门时返回 null
     */
    private Long collegeDeptId(Long collegeId)
    {
        if (collegeId == null)
        {
            return null;
        }
        OrgCollege college = orgCollegeMapper.selectOne(Wrappers.<OrgCollege>lambdaQuery()
                .eq(OrgCollege::getCollegeId, collegeId)
                .last("limit 1"));
        return college == null ? null : college.getDeptId();
    }

    // ==================== 校验 ====================

    /**
     * 校验用户存在、未删除、未停用
     *
     * @param userId 用户ID
     * @return 用户对象（其 roles 已由 selectUserById 的 selectUserVo 带出，供角色幂等判断复用）
     */
    private SysUser requireActiveUser(Long userId)
    {
        if (userId == null)
        {
            throw new ServiceException("用户ID不能为空");
        }
        SysUser user = sysUserService.selectUserById(userId);
        if (user == null || !SYS_USER_DEL_FLAG_EXIST.equals(user.getDelFlag()))
        {
            throw new ServiceException(StringUtils.format("用户不存在：{}", userId));
        }
        if (!SYS_USER_STATUS_NORMAL.equals(user.getStatus()))
        {
            throw new ServiceException(StringUtils.format("用户已停用：{}（{}），请先启用后再绑定专业",
                    userId, user.getUserName()));
        }
        return user;
    }

    /**
     * 校验专业存在且未逻辑删除
     *
     * <p>刻意不用 {@code OrgNameMapper#selectCollegeIdByMajorId}：那个查询按类注释是给名称展示用的，
     * <b>不带 del_flag 过滤</b>，且「专业不存在」与「存在但 college_id 为 null」都返回 null，区分不开，
     * 拿来做存在性校验会放过已删除的专业。
     *
     * @param majorId 专业ID
     * @return 专业对象（顺带拿到 majorName / majorCode / collegeId）
     */
    private OrgMajor requireActiveMajor(Long majorId)
    {
        if (majorId == null)
        {
            throw new ServiceException("专业ID不能为空");
        }
        OrgMajor major = orgMajorMapper.selectOne(Wrappers.<OrgMajor>lambdaQuery()
                .eq(OrgMajor::getMajorId, majorId)
                .eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (major == null)
        {
            throw new ServiceException(StringUtils.format("专业不存在或已删除：{}", majorId));
        }
        return major;
    }

    // ==================== 绑定写入 ====================

    /**
     * 首绑：新增一行 sys_user_ext
     *
     * @return 是否真的写入了（恒为 true，保留返回值是为了让调用处表达式统一）
     */
    private boolean insertBind(Long userId, Long majorId, Long collegeId)
    {
        SysUserExt row = new SysUserExt();
        row.setUserId(userId);
        row.setUserType(USER_TYPE_PROF);
        row.setMajorId(majorId);
        row.setCollegeId(collegeId);
        row.setAccountSource(ACCOUNT_SOURCE_MANUAL);
        try
        {
            if (sysUserExtMapper.insert(row) <= 0)
            {
                throw new ServiceException("绑定专业失败，请重试");
            }
        }
        catch (DuplicateKeyException e)
        {
            // 并发首绑：两个请求都读到 null，先落库的赢，后到的被主键 user_id 拦住。
            // 这里不做补偿复用——第二次调用改绑即可，报清楚比静默吞掉好。
            log.warn("并发绑定冲突：userId={}, majorId={}", userId, majorId, e);
            throw new ServiceException("该账号已被他人绑定，请刷新后重试");
        }
        return true;
    }

    /**
     * 改绑 / 幂等重放：身份为「专业负责人」或「无身份」时允许
     *
     * @return 是否真的改动了库（false = 重复绑同一专业，幂等直接返回）
     */
    private boolean updateBind(SysUserExt existing, Long userId, Long majorId, Long collegeId)
    {
        String currentType = existing.getUserType();
        // 无身份（null / 'staff'）也可改绑：绑专业这个动作本身就等于「授予专业负责人」，
        // 库里 222/223/224/225 那类「有部门没绑定」的行、以及学院侧解绑后回落的 'staff'
        // 行，都该走得通，否则「解绑学院 → 改绑专业」会被自己的护栏挡住。
        boolean stampType = currentType == null || USER_TYPE_STAFF.equals(currentType);
        if (!stampType && !USER_TYPE_PROF.equals(currentType))
        {
            // 204~209 是 user_type='expert' 且带 expert_id / bind_batch_id，
            // 202 是 college_admin。覆盖会冲掉这些数据且不可逆，故拒绝并说明当前身份，
            // 让操作员知道下一步该做什么，而不是只看到一句「绑定失败」。
            throw new ServiceException(StringUtils.format(
                    "该账号当前业务身份为「{}」{}，不能改绑为专业负责人。如需变更请另建账号。",
                    userTypeLabel(currentType), bindBatchSuffix(existing)));
        }
        if (majorId.equals(existing.getMajorId()) && !stampType)
        {
            // 重复绑同一专业：成功但不写库（接口幂等要求）。
            // 注意这里也不能"顺便清一下"其他列——updateById 走 NOT_NULL 策略会跳过 null，
            // 技术上清不掉 expert_id / bind_batch_id，本接口也不打算提供解绑能力。
            return false;
        }
        SysUserExt patch = new SysUserExt();
        patch.setUserId(userId);
        patch.setMajorId(majorId);
        patch.setCollegeId(collegeId);
        if (stampType)
        {
            // 原本无身份的行顺手补上身份：绑专业即「授予专业负责人」，
            // 留着 'staff'/空 会让这条绑定在按身份筛的页面里显示成无身份
            patch.setUserType(USER_TYPE_PROF);
        }
        if (sysUserExtMapper.updateById(patch) <= 0)
        {
            throw new ServiceException("改绑专业失败，请重试");
        }
        return true;
    }

    // ==================== 角色联动 ====================

    /**
     * 确保账号已授 {@code major_leader} 角色（幂等）
     *
     * @param user 目标用户（roles 已由 selectUserById 带出，无需再查 sys_user_role）
     * @return 本次是否新授了角色
     */
    private boolean ensureMajorLeaderRole(SysUser user)
    {
        if (hasRole(user, MAJOR_LEADER_ROLE_KEY))
        {
            return false;
        }
        SysRole role = requireRole(MAJOR_LEADER_ROLE_KEY);
        SysUserRole link = new SysUserRole();
        link.setUserId(user.getUserId());
        link.setRoleId(role.getRoleId());
        try
        {
            // SysUserRoleMapper 没有单条 insert，批量方法的单元素用法即单条
            sysUserRoleMapper.batchUserRole(Collections.singletonList(link));
        }
        catch (DuplicateKeyException e)
        {
            // (user_id, role_id) 联合主键兜底：并发下另一请求刚授过，按幂等成功处理
            log.info("角色已存在，按幂等跳过：userId={}, roleKey={}", user.getUserId(), MAJOR_LEADER_ROLE_KEY);
            return false;
        }
        log.info("已授专业负责人角色：userId={}, roleId={}", user.getUserId(), role.getRoleId());
        return true;
    }

    /**
     * 判断用户是否已持某角色
     *
     * @param user 用户（roles 为 selectUserById 带出的角色集合，可能为 null）
     * @param roleKey 角色标识
     * @return 已持有返回 true
     */
    private boolean hasRole(SysUser user, String roleKey)
    {
        List<SysRole> roles = user.getRoles();
        if (roles == null || roles.isEmpty())
        {
            return false;
        }
        for (SysRole role : roles)
        {
            if (roleKey.equals(role.getRoleKey()))
            {
                return true;
            }
        }
        return false;
    }

    /**
     * 按 role_key 取角色
     *
     * @param roleKey 角色标识
     * @return 角色
     */
    private SysRole requireRole(String roleKey)
    {
        SysRole query = new SysRole();
        query.setRoleKey(roleKey);
        return sysRoleMapper.selectRoleList(query).stream()
                // selectRoleList 的 roleKey 是 like 模糊匹配，必须再精确过滤一次
                .filter(role -> roleKey.equals(role.getRoleKey()))
                .findFirst()
                .orElseThrow(() -> new ServiceException(StringUtils.format(
                        "专业负责人角色未初始化（sys_role.role_key={}），请先执行角色初始化 SQL", roleKey)));
    }

    // ==================== 组装 ====================

    /**
     * 组装出参（学院名走名称服务的批量接口回填，专业名直接用实体上的字段）
     */
    private UserMajorBindVo buildVo(SysUser user, OrgMajor major, Long collegeId, boolean firstBind)
    {
        UserMajorBindVo vo = new UserMajorBindVo();
        vo.setUserId(user.getUserId());
        vo.setUserName(user.getUserName());
        vo.setDisplayName(StringUtils.isNotEmpty(user.getNickName()) ? user.getNickName() : user.getUserName());
        vo.setMajorId(major.getMajorId());
        vo.setMajorName(major.getMajorName());
        vo.setCollegeId(collegeId);
        if (collegeId != null)
        {
            vo.setCollegeName(orgNameService.collegeNames(Collections.singletonList(collegeId)).get(collegeId));
        }
        vo.setFirstBind(firstBind);
        return vo;
    }

    /**
     * 审计用的可读业务编码
     *
     * @return 形如 user=major01/major=080901（用专业编码而非主键，翻日志时能直接看懂）
     */
    private String buildBizCode(SysUser user, OrgMajor major)
    {
        return StringUtils.format("user={}/major={}", user.getUserName(), major.getMajorCode());
    }

    /**
     * 业务身份的中文名，未知值回落原值
     */
    private String userTypeLabel(String userType)
    {
        if (StringUtils.isEmpty(userType))
        {
            return "未知";
        }
        String label = USER_TYPE_LABELS.get(userType);
        return label == null ? userType : label;
    }

    /**
     * 评审专家那类带批次绑定的身份，错误信息里补一句批次，便于定位
     *
     * @return 形如「（绑定批次 1）」；无批次绑定返回空串
     */
    private String bindBatchSuffix(SysUserExt ext)
    {
        return ext.getBindBatchId() == null ? "" : StringUtils.format("（绑定批次 {}）", ext.getBindBatchId());
    }
}
