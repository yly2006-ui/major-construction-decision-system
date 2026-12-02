package com.ruoyi.sztb.support.service.impl;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysRole;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.domain.SysUserRole;
import com.ruoyi.system.mapper.SysRoleMapper;
import com.ruoyi.system.mapper.SysUserRoleMapper;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.domain.entity.SysUserExt;
import com.ruoyi.sztb.support.domain.vo.UserCollegeBindVo;
import com.ruoyi.sztb.support.mapper.SysUserDeptMapper;
import com.ruoyi.sztb.support.mapper.SysUserExtMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IOrgNameService;
import com.ruoyi.sztb.support.service.IUserCollegeBindService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 账号绑定学院服务实现
 *
 * <p>与 {@link UserMajorBindServiceImpl} 是对称的写侧，纪律也一样，差别只在
 * <b>本接口写两张表</b>：业务侧 {@code sys_user_ext.college_id}，若依侧 {@code sys_user.dept_id}。
 *
 * <p><b>六条纪律</b>：
 *
 * <ol>
 *   <li><b>必须写 college_id</b>。判权读的是 {@code sys_user_ext.college_id}
 *       （{@code FillPermissionSupport#currentScope}），不读角色、也不读 {@code sys_user.dept_id}。
 *       只把部门选对等于没绑 —— 222/223/224/225 就是这么来的。</li>
 *   <li><b>部门由学院反推，不接受前端传入</b>。{@code org_college.dept_id} 是现成映射，
 *       两个值各传各的必然漂移（账号 239：业务绑学院 2、部门却在根节点 100）。</li>
 *   <li><b>不是无脑 upsert</b>。库里已有 {@code user_type='prof'}（带 major_id）与
 *       {@code user_type='expert'}（带 expert_id / bind_batch_id）的行，覆盖会断掉专业线/专家线
 *       且不可逆，故非学院管理员身份一律拒绝。{@code leader} / {@code office} 也拒绝 ——
 *       给它们绑学院是把「不受限」收窄成「只看一个学院」，方向反了。</li>
 *   <li><b>部门要能修复，不只是首绑时写</b>。重复绑同一学院时若部门对不上
 *       （历史脏数据、或若依侧被单独改过），本次要把它掰回来。所以 dept 的比对
 *       与 ext 的比对分开算，任一有变都要落库并记审计。</li>
 *   <li><b>部门更新走定向 UPDATE</b>，不用 {@code ISysUserService#updateUser} ——
 *       后者会先删后插 {@code sys_user_role}，只改部门会把角色清空。见 {@code SysUserDeptMapper}。</li>
 *   <li><b>角色与绑定同事务</b>。危险状态是「有 {@code college_admin} 角色 + {@code college_id} 为空」，
 *       本类把它绑成一个原子动作，让这条路径不可能产出该状态。
 *       先例：{@code EvalExpertAccountServiceImpl#createAndBindSysUser}、
 *       {@code UserMajorBindServiceImpl#ensureMajorLeaderRole}。</li>
 * </ol>
 *
 * @author ocy
 */
@Service
@Slf4j
public class UserCollegeBindServiceImpl implements IUserCollegeBindService
{
    /** 业务身份：学院管理员（字典 eval_user_type） */
    private static final String USER_TYPE_COLLEGE_ADMIN = "college_admin";

    /**
     * 业务身份：无业务身份（{@code sys_user_ext.user_type} 的建表默认值）
     *
     * <p><b>不能拿 null 表示「无身份」</b>：该列是 {@code VARCHAR(24) NOT NULL DEFAULT 'staff'}，
     * 置 null 会撞 {@code SQLIntegrityConstraintViolationException: Column 'user_type' cannot be null}
     * （2026-10-11 实测踩到，解绑事务整体回滚）。清空身份一律回落本常量。
     */
    private static final String USER_TYPE_STAFF = "staff";

    /** 账号来源：人工绑定（字典无对应项，与 batch_auto 相对） */
    private static final String ACCOUNT_SOURCE_MANUAL = "manual";

    /** 学院管理员角色 role_key（sys_role.role_key） */
    private static final String COLLEGE_ADMIN_ROLE_KEY = "college_admin";

    /** org_college.del_flag：存在 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** sys_dept.del_flag：已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /**
     * sys_user.del_flag：存在
     *
     * <p>必须自己判：{@code ISysUserService#selectUserById} 的 SQL 只有 {@code where user_id = ?}，
     * <b>不过滤 del_flag</b>（ruoyi-system 的 SysUserMapper.xml），软删用户照样查得出来。
     */
    private static final String SYS_USER_DEL_FLAG_EXIST = "0";

    /** sys_user.status：正常 */
    private static final String SYS_USER_STATUS_NORMAL = "0";

    /**
     * 若依部门树根节点（「闽江学院」100）
     *
     * <p>解绑时把「归属部门」还原到这里 —— 与 bind 联动写部门对称（bind 由
     * {@code org_college.dept_id} 反推、把 dept 改成学院部门；解绑就该改回中性的根节点）。
     * 不还原的话：用户管理页按部门列人时，已解绑的人还挂在学院部门下，
     * 而学院管理页的「学院管理员」列读的是业务绑定、已经没有他 —— 两页对不上
     * （2026-10-11 用户拍板：一致由系统保证，不靠人工记）。
     *
     * <p>与 {@code OrgCollegeServiceImpl#COLLEGE_DEPT_PARENT_ID} 是同一个节点（那里是
     * 「自动建同名部门时挂到哪个父节点」），两处独立声明，换库/改根时一起改。
     */
    private static final Long ROOT_DEPT_ID = 100L;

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

    @Autowired
    private SysUserDeptMapper sysUserDeptMapper;

    @Autowired
    private OrgCollegeMapper orgCollegeMapper;

    @Autowired
    private ISysUserService sysUserService;

    @Autowired
    private ISysDeptService sysDeptService;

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
    public UserCollegeBindVo bindCollege(Long userId, Long collegeId)
    {
        SysUser user = requireActiveUser(userId);
        OrgCollege college = requireActiveCollege(collegeId);
        // 反推部门：org_college.dept_id 是学院 ↔ 若依部门的现成映射，且已校验其在 sys_dept 里未删除
        Long deptId = requireMappedDept(college);

        SysUserExt existing = sysUserExtMapper.selectById(userId);
        boolean firstBind = existing == null;
        boolean extChanged = firstBind
                ? insertBind(userId, collegeId)
                : updateBind(existing, userId, collegeId);
        // 部门与绑定分开算变更：重复绑同一学院时 dept 仍可能对不上（历史脏数据），本次要掰回来
        boolean deptChanged = !deptId.equals(user.getDeptId());
        if (deptChanged)
        {
            if (sysUserDeptMapper.updateUserDept(userId, deptId) <= 0)
            {
                throw new ServiceException("联动更新归属部门失败，请重试");
            }
            log.info("已联动更新账号归属部门：userId={}, deptId={}（原 {}）", userId, deptId, user.getDeptId());
        }
        boolean roleGranted = ensureCollegeAdminRole(user);

        // 什么都没动就不记审计：本仓对纯噪声日志是有意识的（见 SztbAuditAction 模块 04 那段注释）。
        // 「不动」只可能是重复绑同一学院、部门本就一致、且角色本就在 —— 那是一次幂等重放，不是一次变更。
        if (extChanged || deptChanged || roleGranted)
        {
            // 写完重读再进审计：patch 对象只带变更字段，直接当 after 传会把没动的列记成 null
            SysUserExt after = sysUserExtMapper.selectById(userId);
            bizAuditService.recordChange(SztbAuditModule.AUTH, SztbAuditAction.USER_COLLEGE_BIND,
                    BIZ_TYPE_USER_EXT, userId, buildBizCode(user, college), existing, after, false);
        }
        else
        {
            log.info("绑定学院为幂等重放，未产生变更：userId={}, collegeId={}", userId, collegeId);
        }

        log.info("账号绑定学院完成：userId={}, userName={}, collegeId={}, collegeName={}, deptId={}, "
                        + "首绑={}, 部门变更={}, 新授角色={}",
                userId, user.getUserName(), collegeId, college.getCollegeName(), deptId,
                firstBind, deptChanged, roleGranted);
        return buildVo(user, college, deptId, firstBind);
    }

    /**
     * 解除账号的学院管理员绑定（bindCollege 的逆向动作，2026-10-11 新增）
     *
     * <p>为什么敢提供解绑了：当初的顾虑是「college_id 置空 = 落进 unrestricted（全校可见）」，
     * 那是<b>只清归属列、留着角色</b>的解法才有的提权。本方法把 {@code college_admin} 角色
     * 一并回收 —— 没有角色的账号进不了任何业务页面，unrestricted 分支对它不可达，
     * 提权路径在构造上就不存在。这也是「解绑必须成套回收」的原因：四处少动任何一处，
     * 要么留提权口子（不清角色），要么留左右不一致（不清 dean_user_id 引用、不还原 dept，
     * 后者会让用户管理页还按部门把他算在学院里）。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public UserCollegeBindVo unbindCollege(Long userId)
    {
        // 与 bind 不同点：允许停用中的账号解绑 —— 「先停用再清理」是合法运维路径，
        // 要求先启用反而逼操作员把停用账号临时变回可用态，平白多一个危险窗口
        SysUser user = requireExistingUser(userId);
        SysUserExt existing = sysUserExtMapper.selectById(userId);

        // 身份护栏与 bindCollege 的 requireBindableIdentity 同一白名单口径，方向相反：
        // 能解绑的只有「学院管理员 / 无身份」——prof / expert 的归属列是另一条线的判权依据，
        // leader / office 本就不该有学院绑定，身份不明（库外 user_type）时宁可让操作员先改对
        if (existing != null)
        {
            requireUnbindableIdentity(existing);
        }

        // ① 清 org_college.dean_user_id 残留引用（可能不止一个学院挂着他的名字）
        int deanRefsCleared = clearDeanReferences(userId);

        // ② 还原若依部门到根节点 —— bind 联动把 dept 改成了学院部门，解绑对称改回，
        //    否则用户管理页（读 dept）还把他挂在学院下、学院管理页（读绑定）已经没有他，两页对不上
        boolean deptRestored = restoreDeptToRoot(user, existing);

        // ③ 置空业务侧归属：college_id 置空、user_type 回落 'staff'（=无业务身份）。
        //    ⚠ user_type 是 NOT NULL 列（DEFAULT 'staff'），只能写 'staff' 不能写 null ——
        //    2026-10-11 首次上线的解绑实现试图置 null，撞 SQLIntegrityConstraintViolation 整体回滚。
        //    回落 'staff' 而不是保留 'college_admin'：留着会在按身份筛的页面里显示成一个
        //    「没有学院的学院管理员」；且 bind 的护栏把 'staff' 与 null 同视为「无身份」，
        //    身份清零后仍可重新绑学院/专业（见 requireBindableIdentity）。
        boolean extChanged = false;
        if (existing != null && existing.getCollegeId() != null)
        {
            // updateById 走 NOT_NULL 策略跳过 null 列，清空必须走 UpdateWrapper 显式 set
            extChanged = sysUserExtMapper.update(null, Wrappers.<SysUserExt>lambdaUpdate()
                    .set(SysUserExt::getCollegeId, null)
                    .set(SysUserExt::getUserType, USER_TYPE_STAFF)
                    .eq(SysUserExt::getUserId, userId)) > 0;
        }

        // ④ 回收角色 —— 这是堵提权的那一步，见方法头注释
        boolean roleRevoked = removeCollegeAdminRole(user);

        boolean unbound = deanRefsCleared > 0 || deptRestored || extChanged || roleRevoked;
        if (unbound)
        {
            SysUserExt after = sysUserExtMapper.selectById(userId);
            bizAuditService.recordChange(SztbAuditModule.AUTH, SztbAuditAction.USER_COLLEGE_UNBIND,
                    BIZ_TYPE_USER_EXT, userId, buildUnbindBizCode(user), existing, after, false);
        }
        else
        {
            log.info("解绑学院为幂等重放，未产生变更：userId={}, userName={}", userId, user.getUserName());
        }

        log.info("账号解绑学院完成：userId={}, userName={}, 归属变更={}, 还原部门={}, 清理dean引用={}处, 回收角色={}",
                userId, user.getUserName(), extChanged, deptRestored, deanRefsCleared, roleRevoked);
        return buildUnbindVo(user, unbound);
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
            throw new ServiceException(StringUtils.format("用户已停用：{}（{}），请先启用后再绑定学院",
                    userId, user.getUserName()));
        }
        return user;
    }

    /**
     * 校验用户存在且未删除（解绑专用，不要求启用状态）
     *
     * <p>与 {@link #requireActiveUser} 的唯一差别：允许 {@code status='1'} 停用账号 ——
     * 「先停用再清理归属」是合法运维路径，见 {@link #unbindCollege(Long)}。
     *
     * @param userId 用户ID
     * @return 用户对象（roles 已由 selectUserById 带出，供角色回收判断复用）
     */
    private SysUser requireExistingUser(Long userId)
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
        return user;
    }

    /**
     * 断言该账号的业务身份允许解绑学院（与 {@link #requireBindableIdentity} 反向同口径）
     *
     * <p>放行的只有「学院管理员」与「无身份」：带着 {@code major_id} / {@code expert_id}
     * 的账号即使 college_id 恰好有值，也属于专业线/专家线的数据，本接口一概不碰；
     * {@code leader} / {@code office} 本就不该有学院绑定，出现即数据异常，报清楚比猜好。
     *
     * @param existing 该账号现有的绑定行（非 null）
     */
    private void requireUnbindableIdentity(SysUserExt existing)
    {
        if (existing.getMajorId() != null || existing.getExpertId() != null)
        {
            throw new ServiceException(StringUtils.format(
                    "该账号当前业务身份为「{}」{}，学院绑定不属于本接口管辖，不予解绑。",
                    existing.getMajorId() != null ? "专业负责人" : "评审专家",
                    bindBatchSuffix(existing)));
        }
        String currentType = existing.getUserType();
        if (isNoIdentity(currentType) || USER_TYPE_COLLEGE_ADMIN.equals(currentType))
        {
            return;
        }
        throw new ServiceException(StringUtils.format(
                "该账号当前业务身份为「{}」，学院绑定不属于本接口管辖，不予解绑。",
                userTypeLabel(currentType)));
    }

    /**
     * 判据：{@code user_type} 是否表示「无业务身份」
     *
     * <p>两个值等价：{@code null}（历史行）与 {@code 'staff'}（建表默认值、
     * 以及解绑后回落的值）。见 {@link #USER_TYPE_STAFF} 的说明。
     *
     * @param userType sys_user_ext.user_type
     * @return 无身份返回 true
     */
    private boolean isNoIdentity(String userType)
    {
        return userType == null || USER_TYPE_STAFF.equals(userType);
    }

    /**
     * 还原账号的若依「归属部门」到部门树根节点（解绑的第四处联动）
     *
     * <p><b>为什么解绑要碰 dept</b>：bind 是「一次写两头」——除了 {@code sys_user_ext.college_id}，
     * 还会把 {@code sys_user.dept_id} 联动改成该学院的映射部门。解绑若不动它，就会出现
     * 「用户管理页按部门列人时他还挂在学院下（读 dept）、学院管理页的管理员列已经没有他（读绑定）」
     * ——两页对不上。2026-10-11 用户拍板让系统保证一致，故解绑对称还原。
     *
     * <p><b>只在 dept 确实等于该学院映射部门时才动</b>：若账号的部门已被改成别处
     * （换岗、人工调整），那是别处的信息，不该被一次解绑冲掉。学院本身即使已逻辑删除
     * 也要照查（这里刻意不带 del_flag 过滤）—— 还原部门只依赖 {@code org_college.dept_id}
     * 这个映射值，与学院是否存活无关。
     *
     * @param user     目标用户（含解绑前的 deptId）
     * @param existing 解绑前的绑定行（可能为 null = 本来就没绑过）
     * @return 本次是否真的还原了部门
     */
    private boolean restoreDeptToRoot(SysUser user, SysUserExt existing)
    {
        if (existing == null || existing.getCollegeId() == null)
        {
            return false;
        }
        Long currentDept = user.getDeptId();
        if (currentDept == null || ROOT_DEPT_ID.equals(currentDept))
        {
            return false;
        }
        OrgCollege college = orgCollegeMapper.selectOne(Wrappers.<OrgCollege>lambdaQuery()
                .eq(OrgCollege::getCollegeId, existing.getCollegeId())
                .last("limit 1"));
        if (college == null || college.getDeptId() == null)
        {
            log.info("解绑不还原部门：原学院未映射部门（userId={}, collegeId={}）",
                    user.getUserId(), existing.getCollegeId());
            return false;
        }
        if (!college.getDeptId().equals(currentDept))
        {
            log.info("解绑不还原部门：该账号部门不在原学院的映射部门上，按他处归属保留（userId={}, deptId={}, 学院映射部门={}）",
                    user.getUserId(), currentDept, college.getDeptId());
            return false;
        }
        if (sysUserDeptMapper.updateUserDept(user.getUserId(), ROOT_DEPT_ID) <= 0)
        {
            throw new ServiceException("解绑时还原归属部门失败，请重试");
        }
        log.info("已还原账号归属部门到根节点：userId={}, deptId={} → {}", user.getUserId(), currentDept, ROOT_DEPT_ID);
        return true;
    }

    /**
     * 清掉 {@code org_college.dean_user_id} 指向该账号的残留引用
     *
     * <p>为什么解绑要碰 org_college：前端「移除管理员」会先改学院本体（把 dean_user_id
     * 换成新首位）再调解绑，但用户页/接口直调、以及「移除的是最后一位管理员」（此时
     * 学院编辑接口对 null 走 NOT_NULL 跳过、清不掉单值列）都会留下悬挂引用 ——
     * 不清的话学院页还挂着他的名字、判权却已无归属。引用无外键、可能不止一个学院，逐行清。
     *
     * @param userId 用户ID
     * @return 清掉的引用数
     */
    private int clearDeanReferences(Long userId)
    {
        return orgCollegeMapper.update(null, Wrappers.<OrgCollege>lambdaUpdate()
                .set(OrgCollege::getDeanUserId, null)
                .eq(OrgCollege::getDeanUserId, userId)
                .eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL));
    }

    /**
     * 回收账号的 {@code college_admin} 角色（幂等）
     *
     * <p>这是解绑<b>堵提权口子的那一步</b>：只清 {@code college_id} 不收角色，
     * 账号会落进「两条绑定都为空 = unrestricted（全校可见）」分支 —— 把角色一并拿走后，
     * 账号不再持有任何业务菜单/权限，unrestricted 对它不可达。
     *
     * @param user 目标用户（roles 已由 selectUserById 带出，无需再查 sys_user_role）
     * @return 本次是否真的回收了角色
     */
    private boolean removeCollegeAdminRole(SysUser user)
    {
        if (!hasRole(user, COLLEGE_ADMIN_ROLE_KEY))
        {
            return false;
        }
        SysRole role = requireRole(COLLEGE_ADMIN_ROLE_KEY);
        SysUserRole link = new SysUserRole();
        link.setUserId(user.getUserId());
        link.setRoleId(role.getRoleId());
        if (sysUserRoleMapper.deleteUserRoleInfo(link) <= 0)
        {
            // selectUserById 带出的 roles 与 sys_user_role 理论上同源，走到这里说明有漂移；
            // 不当致命错处理（幂等语义），但要留痕
            log.warn("回收学院管理员角色时影响行数为 0（角色快照与角色表漂移？）：userId={}, roleId={}",
                    user.getUserId(), role.getRoleId());
            return false;
        }
        log.info("已回收学院管理员角色：userId={}, roleId={}", user.getUserId(), role.getRoleId());
        return true;
    }

    /**
     * 校验学院存在且未逻辑删除
     *
     * <p>不用 {@code IOrgNameService#collegeNames} 那类名称查询做校验：它们按类注释是给展示用的，
     * 不区分「不存在」与「已删除」，拿来做存在性校验会放过已删除的学院。
     *
     * @param collegeId 学院ID
     * @return 学院对象（顺带拿到 collegeName / deptId）
     */
    private OrgCollege requireActiveCollege(Long collegeId)
    {
        if (collegeId == null)
        {
            throw new ServiceException("学院ID不能为空");
        }
        OrgCollege college = orgCollegeMapper.selectOne(Wrappers.<OrgCollege>lambdaQuery()
                .eq(OrgCollege::getCollegeId, collegeId)
                .eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (college == null)
        {
            throw new ServiceException(StringUtils.format("学院不存在或已删除：{}", collegeId));
        }
        return college;
    }

    /**
     * 取学院映射的若依部门，并确认它在 {@code sys_dept} 里仍然可用
     *
     * <p>两道检查都不能省：
     * <ul>
     *   <li><b>dept_id 为空</b> —— 历史或手工建的学院可能是空的。此时没有部门可写，
     *       要么整体拒绝、要么写一半（绑了学院、部门没动），后者正是本次要消灭的状态，故拒绝。</li>
     *   <li><b>部门已被删除</b> —— {@code org_college.dept_id} 无外键、无唯一索引，
     *       且若依「部门管理」删部门时并不知道 {@code org_college}，会留下悬空引用
     *       （本仓已知未解决项）。照着悬空 dept_id 写会把用户的部门指到一个已删节点上。</li>
     * </ul>
     *
     * @param college 学院
     * @return 可用的部门ID
     */
    private Long requireMappedDept(OrgCollege college)
    {
        Long deptId = college.getDeptId();
        if (deptId == null || deptId == 0L)
        {
            throw new ServiceException(StringUtils.format(
                    "学院「{}」未映射若依部门，无法绑定；请先在学院档案里指定映射部门",
                    college.getCollegeName()));
        }
        SysDept dept = sysDeptService.selectDeptById(deptId);
        // 若依的 selectDeptById 只按 dept_id 查，不过滤 del_flag，所以删除态要自己判
        if (dept == null || DEL_FLAG_DELETED.equals(dept.getDelFlag()))
        {
            throw new ServiceException(StringUtils.format(
                    "学院「{}」映射的若依部门不存在或已删除：deptId={}；请先在部门管理里修复该映射",
                    college.getCollegeName(), deptId));
        }
        return deptId;
    }

    // ==================== 绑定写入 ====================

    /**
     * 首绑：新增一行 sys_user_ext
     *
     * @return 是否真的写入了（恒为 true，保留返回值是为了让调用处表达式统一）
     */
    private boolean insertBind(Long userId, Long collegeId)
    {
        SysUserExt row = new SysUserExt();
        row.setUserId(userId);
        row.setUserType(USER_TYPE_COLLEGE_ADMIN);
        row.setCollegeId(collegeId);
        row.setAccountSource(ACCOUNT_SOURCE_MANUAL);
        try
        {
            if (sysUserExtMapper.insert(row) <= 0)
            {
                throw new ServiceException("绑定学院失败，请重试");
            }
        }
        catch (DuplicateKeyException e)
        {
            // 并发首绑：两个请求都读到 null，先落库的赢，后到的被主键 user_id 拦住。
            // 这里不做补偿复用——第二次调用改绑即可，报清楚比静默吞掉好。
            log.warn("并发绑定冲突：userId={}, collegeId={}", userId, collegeId, e);
            throw new ServiceException("该账号已被他人绑定，请刷新后重试");
        }
        return true;
    }

    /**
     * 改绑 / 幂等重放：仅在身份是可绑学院时允许
     *
     * @return 是否真的改动了库（false = 重复绑同一学院，幂等直接返回）
     */
    private boolean updateBind(SysUserExt existing, Long userId, Long collegeId)
    {
        requireBindableIdentity(existing);
        // 无身份 = null 或 'staff'（解绑回落值/建表默认值）→ 本次要补写 college_admin
        boolean stampType = isNoIdentity(existing.getUserType());
        if (collegeId.equals(existing.getCollegeId()) && !stampType)
        {
            // 重复绑同一学院：成功但不写库（接口幂等要求）。
            // 注意这里也不能"顺便清一下"其他列——updateById 走 NOT_NULL 策略会跳过 null，
            // 技术上清不掉 expert_id / bind_batch_id；解绑是另一套动作，见 unbindCollege。
            return false;
        }
        SysUserExt patch = new SysUserExt();
        patch.setUserId(userId);
        patch.setCollegeId(collegeId);
        if (stampType)
        {
            // 空身份行顺手补上身份：绑学院这个动作本身就等于「授予学院管理员」，
            // 留着 user_type 为空会让这条绑定在按身份筛的页面（用户与角色总览）里显示成空白。
            patch.setUserType(USER_TYPE_COLLEGE_ADMIN);
        }
        if (sysUserExtMapper.updateById(patch) <= 0)
        {
            throw new ServiceException("改绑学院失败，请重试");
        }
        return true;
    }

    /**
     * 断言该账号的业务身份允许绑学院
     *
     * <p>放行的只有两种：<b>还没有业务身份</b>（{@code user_type} 为空）、
     * 以及<b>已经是学院管理员</b>。其余一律拒绝，理由分两类：
     * <ul>
     *   <li>{@code prof} / {@code expert}：覆盖会冲掉 {@code major_id} / {@code expert_id} /
     *       {@code bind_batch_id}，断掉专业线或专家线且不可逆。</li>
     *   <li>{@code leader} / {@code office}：它们是「两条绑定都为空 = 不受限」的语义
     *       （{@code FillPermissionSupport} 的注释明说这是给教务处/校领导准备的），
     *       绑上学院等于把全校可见收窄成一个学院 —— 是降权，不是本次要做的动作。</li>
     * </ul>
     *
     * <p>{@code prof} / {@code expert} 另外单独兜一道 {@code major_id} / {@code expert_id}：
     * 只要这两列有值，即便 {@code user_type} 是空的也拒绝 —— 判权走
     * 「先看专业绑定、再看学院绑定」的顺序（{@code FillPermissionSupport#applyScope}），
     * 带着 {@code major_id} 再写 {@code college_id}，学院会被专业整个盖住，
     * 结果与操作员在页面上看到的完全不符。
     *
     * <p><b>这条规则是白名单，不是黑名单</b>：{@code user_type} 取字典
     * {@code eval_user_type}（leader / office / college_admin / prof / expert / sysadmin）。
     * ★ 2026-10-11 修正：{@code null} 与 {@code 'staff'} 都算「无身份」并放行 ——
     * {@code 'staff'} 是 {@code sys_user_ext.user_type} 的建表默认值，也是解绑后回落的值，
     * 把它当「库外值」拒绝会让「解绑 → 再绑回来」这条路径断掉（原注释把它列为库外值属误判）。
     * 其余未知值（既不是无身份也不是已知身份）仍然拒绝：身份不明时宁可让操作员先改对，不要猜。
     * 与 {@code UserMajorBindServiceImpl#updateBind} 同口径。
     *
     * @param existing 该账号现有的绑定行
     */
    private void requireBindableIdentity(SysUserExt existing)
    {
        String currentType = existing.getUserType();
        if (existing.getMajorId() != null || existing.getExpertId() != null)
        {
            // 带绑定却没写身份（或身份被人改坏了）时，把带的那一项说清楚，
            // 否则操作员会以为「身份是空的怎么还不让绑」
            throw new ServiceException(StringUtils.format(
                    "该账号当前业务身份为「{}」{}，不能改绑为学院管理员。如需变更请另建账号。",
                    existing.getMajorId() != null ? "专业负责人" : "评审专家",
                    bindBatchSuffix(existing)));
        }
        if (isNoIdentity(currentType) || USER_TYPE_COLLEGE_ADMIN.equals(currentType))
        {
            return;
        }
        throw new ServiceException(StringUtils.format(
                "该账号当前业务身份为「{}」，不能改绑为学院管理员。如需变更请另建账号。",
                userTypeLabel(currentType)));
    }

    // ==================== 角色联动 ====================

    /**
     * 确保账号已授 {@code college_admin} 角色（幂等）
     *
     * @param user 目标用户（roles 已由 selectUserById 带出，无需再查 sys_user_role）
     * @return 本次是否新授了角色
     */
    private boolean ensureCollegeAdminRole(SysUser user)
    {
        if (hasRole(user, COLLEGE_ADMIN_ROLE_KEY))
        {
            return false;
        }
        SysRole role = requireRole(COLLEGE_ADMIN_ROLE_KEY);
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
            log.info("角色已存在，按幂等跳过：userId={}, roleKey={}", user.getUserId(), COLLEGE_ADMIN_ROLE_KEY);
            return false;
        }
        log.info("已授学院管理员角色：userId={}, roleId={}", user.getUserId(), role.getRoleId());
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
                        "学院管理员角色未初始化（sys_role.role_key={}），请先执行角色初始化 SQL", roleKey)));
    }

    // ==================== 组装 ====================

    /**
     * 组装出参（学院名走名称服务回填，部门名直接查一次 sys_dept —— 单条，不成 N+1）
     */
    private UserCollegeBindVo buildVo(SysUser user, OrgCollege college, Long deptId, boolean firstBind)
    {
        UserCollegeBindVo vo = new UserCollegeBindVo();
        vo.setUserId(user.getUserId());
        vo.setUserName(user.getUserName());
        vo.setDisplayName(StringUtils.isNotEmpty(user.getNickName()) ? user.getNickName() : user.getUserName());
        vo.setCollegeId(college.getCollegeId());
        vo.setCollegeName(college.getCollegeName());
        vo.setDeptId(deptId);
        SysDept dept = sysDeptService.selectDeptById(deptId);
        vo.setDeptName(dept == null ? null : dept.getDeptName());
        vo.setFirstBind(firstBind);
        return vo;
    }

    /**
     * 审计用的可读业务编码
     *
     * @return 形如 user=college4/college=C-AI（用学院编码而非主键，翻日志时能直接看懂）
     */
    private String buildBizCode(SysUser user, OrgCollege college)
    {
        return StringUtils.format("user={}/college={}", user.getUserName(), college.getCollegeCode());
    }

    /**
     * 组装解绑出参：归属已清零，{@code collegeId} 恒为 null，
     * {@code unbound} 让调用方能区分「真的解了」与「本来就没绑」（幂等重放）
     */
    private UserCollegeBindVo buildUnbindVo(SysUser user, boolean unbound)
    {
        UserCollegeBindVo vo = new UserCollegeBindVo();
        vo.setUserId(user.getUserId());
        vo.setUserName(user.getUserName());
        vo.setDisplayName(StringUtils.isNotEmpty(user.getNickName()) ? user.getNickName() : user.getUserName());
        vo.setUnbound(unbound);
        return vo;
    }

    /**
     * 解绑审计用的可读业务编码（此时学院已清零，编码里只有 user 一段）
     */
    private String buildUnbindBizCode(SysUser user)
    {
        return StringUtils.format("user={}", user.getUserName());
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
