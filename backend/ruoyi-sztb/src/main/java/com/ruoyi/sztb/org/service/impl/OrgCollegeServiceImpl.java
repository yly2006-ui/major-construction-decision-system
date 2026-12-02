package com.ruoyi.sztb.org.service.impl;

import java.util.ArrayList;
import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.domain.entity.SysDept;
import com.ruoyi.common.core.domain.entity.SysUser;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.system.service.ISysDeptService;
import com.ruoyi.system.service.ISysUserService;
import com.ruoyi.sztb.org.domain.create.OrgCollegeCreate;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.query.OrgCollegeQuery;
import com.ruoyi.sztb.org.domain.update.OrgCollegeUpdate;
import com.ruoyi.sztb.org.domain.vo.CollegeDeanOptionVo;
import com.ruoyi.sztb.org.domain.vo.CollegeDeptOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgCollegeVo;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.org.mapping.OrgCollegeMapping;
import com.ruoyi.sztb.org.service.IOrgCollegeService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 学院组织服务实现
 *
 * 组织绑定域：学院档案同时是若依行级权限（@DataScope）的挂接点。
 *
 * @author ocy
 */
@Service
public class OrgCollegeServiceImpl implements IOrgCollegeService {

    private static final Logger log = LoggerFactory.getLogger(OrgCollegeServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_COLLEGE = "org_college";

    /** 名称列长度上限（college_name varchar(100)） */
    private static final int NAME_MAX_LENGTH = 100;

    // 【注意】sys_dept.dept_name 是 varchar(30)，比 college_name 的 varchar(100) 短得多，
    // 且本库 sql_mode 含 STRICT_TRANS_TABLES（超长直接报 SQL 错，不会静默截断）。
    // 所以「学院名 → 部门名」这条链路上必须自己卡 30，否则会以 500 的形式炸在 insert 上。
    /** 部门名称列长度上限（sys_dept.dept_name varchar(30)） */
    private static final int DEPT_NAME_MAX_LENGTH = 30;

    /** 学院部门挂接的父节点：若依部门树根 100「若依科技」，既有 200~203 均挂此节点下 */
    private static final Long COLLEGE_DEPT_PARENT_ID = 100L;

    // 【注意】与 EvalExpertAccountServiceImpl 里的同名常量是两处独立声明，改部门名时要一起改。
    // 按名称而非 dept_id 认这个部门，是因为换库重建后自增 id 会漂移，部门名才是人工口径；
    // 放在 Java 侧而不是 SQL 里，是因为本库 mapper XML 全是中文文本表，没有一处中文 SQL 字面量，
    // 不想为这一条过滤开先例（XML 编码一旦被改坏，过滤会静默失效、专家库悄悄混进下拉）。
    /** 专家账号的落位部门名：不是学院，不进「部门ID」下拉候选 */
    private static final String EXPERT_DEPT_NAME = "专家库";

    /** 无登录上下文时的兜底操作人（与 SztbMetaObjectHandler 保持一致） */
    private static final String SYSTEM_OPERATOR = "system";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private OrgCollegeMapper collegeMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    /** 若依部门服务：学院与 sys_dept 的联动建部门/同名同步都走这里 */
    @Autowired
    private ISysDeptService sysDeptService;

    /** 若依用户服务：仅用于学院管理员下拉的兜底查询（按 user_id 取显示名，不查列表、不写） */
    @Autowired
    private ISysUserService sysUserService;

    @Override
    public TableDataInfo<OrgCollegeVo> pageQuery(OrgCollegeQuery query) {
        LambdaQueryWrapper<OrgCollege> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getCollegeCode()), OrgCollege::getCollegeCode, query.getCollegeCode());
        lqw.like(StringUtils.isNotEmpty(query.getCollegeName()), OrgCollege::getCollegeName, query.getCollegeName());
        lqw.eq(StringUtils.isNotEmpty(query.getStatus()), OrgCollege::getStatus, query.getStatus());
        lqw.orderByAsc(OrgCollege::getSortNo);
        lqw.orderByAsc(OrgCollege::getCollegeId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<OrgCollege> list = collegeMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<OrgCollegeVo> orgCollegeVos = OrgCollegeMapping.INSTANCE.to(list);
        TableDataInfo<OrgCollegeVo> table = new TableDataInfo<>(orgCollegeVos , total);
        return table;
    }

    @Override
    public R<OrgCollegeVo> detail(Long collegeId) {
        if (collegeId == null)return R.fail("查询失败，学院ID不能为空");
        OrgCollege college = selectExisting(collegeId);
        if (college == null)return R.fail("查询失败，没有此学院");
        return R.ok(OrgCollegeMapping.INSTANCE.to(college));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(OrgCollegeCreate create) {
        OrgCollege college = OrgCollegeMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        college.setCollegeId(null);
        college.setCollegeCode(StringUtils.trim(college.getCollegeCode()));
        if (StringUtils.isEmpty(college.getStatus()))college.setStatus(STATUS_NORMAL);
        if (college.getSortNo() == null)college.setSortNo(0);
        college.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateCollege(college);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 学院编码全局唯一（uk_college_code），含已逻辑删除的（唯一键不区分 del_flag）
        if (collegeMapper.countByCode(college.getCollegeCode()) > 0)
            return R.fail(StringUtils.format("新增失败，学院编码已存在：{}", college.getCollegeCode()));

        // 部门挂接必须在学院 insert 之前完成：R.fail 是 return 不是抛异常，@Transactional 不会因此回滚，
        // 放到 insert 之后再失败就会留下一条 dept_id 为空的学院。
        String deptInvalid = resolveDeptOnCreate(college);
        if (deptInvalid != null)return R.fail("新增失败，" + deptInvalid);

        boolean save = collegeMapper.insert(college) > 0;
        if (!save)throw new ServiceException("新增学院失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COLLEGE_ADD, BIZ_TYPE_COLLEGE,
                college.getCollegeId(), college.getCollegeCode(), null, college, false);
        log.info("学院已新增：collegeId={}, collegeCode={}", college.getCollegeId(), college.getCollegeCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateCollege(OrgCollegeUpdate update) {
        OrgCollege existing = selectExisting(update.getCollegeId());
        if (existing == null)return R.fail("编辑失败，没有此学院");
        // 学院编码不可修改（uk_college_code）
        if (StringUtils.isNotEmpty(update.getCollegeCode())
                && !update.getCollegeCode().equals(existing.getCollegeCode()))
            return R.fail("编辑失败，学院编码不允许修改，如需变更请新建学院");

        OrgCollege college = OrgCollegeMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值，delFlag 不通过本接口改动（字段不在 Update 中，天然为 null）
        if (StringUtils.isEmpty(college.getCollegeName()))college.setCollegeName(existing.getCollegeName());
        college.setCollegeCode(existing.getCollegeCode());

        String invalid = validateCollege(college);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // 改挂部门时校验目标部门存在；deptId 未传表示沿用原值，不校验
        if (college.getDeptId() != null) {
            String deptInvalid = validateLinkedDept(college.getDeptId());
            if (deptInvalid != null)return R.fail("编辑失败，" + deptInvalid);
        }

        // 与新增同理，部门名同步必须在 updateById 之前，否则失败时会留下「学院已改名、部门名还是旧的」
        Long effectiveDeptId = college.getDeptId() != null ? college.getDeptId() : existing.getDeptId();
        String renameInvalid = syncDeptName(existing, effectiveDeptId, college.getCollegeName());
        if (renameInvalid != null)return R.fail("编辑失败，" + renameInvalid);

        boolean edit = collegeMapper.updateById(college) > 0;
        if (!edit)throw new ServiceException("编辑学院失败");

        OrgCollege updated = selectExisting(update.getCollegeId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COLLEGE_EDIT, BIZ_TYPE_COLLEGE,
                college.getCollegeId(), existing.getCollegeCode(), existing, updated, false);
        log.info("学院已编辑：collegeId={}, collegeCode={}", college.getCollegeId(), college.getCollegeCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteCollege(Long collegeId) {
        OrgCollege existing = selectExisting(collegeId);
        if (existing == null)return R.fail("删除失败，没有此学院");

        // 防孤儿：学院下有专业时不允许删除
        long majorCount = collegeMapper.countMajor(collegeId);
        if (majorCount > 0)
            return R.fail(StringUtils.format("删除失败，该学院下仍有 {} 个专业，不允许删除；请先迁走或删除这些专业",
                    majorCount));

        OrgCollege college = new OrgCollege();
        college.setCollegeId(collegeId);
        college.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = collegeMapper.updateById(college) > 0;
        if (!remove)throw new ServiceException("删除学院失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.COLLEGE_DELETE, BIZ_TYPE_COLLEGE,
                collegeId, existing.getCollegeCode(), existing, null, false);
        // 联动建出来的若依部门不跟着删/停：sys_dept 可能已被用户、角色数据权限引用，
        // 动它会影响别人；学院这边逻辑删除后本就不再参与业务，部门留作历史挂接点。
        log.info("学院已逻辑删除：collegeId={}, collegeCode={}, 映射部门 deptId={} 保留不动",
                collegeId, existing.getCollegeCode(), existing.getDeptId());
        return R.to(remove, null, ACTION_DELETE);
    }

    @Override
    public R<List<CollegeDeptOptionVo>> deptOptions() {
        // 全量下发、不分页：候选是「未被删除的部门」减去树根与专家库，量级是个位数~几十
        List<CollegeDeptOptionVo> options = new ArrayList<>();
        for (CollegeDeptOptionVo option : collegeMapper.selectDeptOptions()) {
            // 专家库是专家账号的落位部门，不是学院映射目标；SQL 只排除树根，中文比较留在这里做
            if (EXPERT_DEPT_NAME.equals(option.getDeptName()))continue;
            options.add(option);
        }
        return R.ok(options);
    }

    @Override
    public R<List<CollegeDeanOptionVo>> deanOptions(Long collegeId) {
        // 学院ID必传（Controller 已强制）：候选口径是「本学院的 + 未绑定的」，
        // 少了它就判不出「本学院」，退回全量就等于把别院的人放回下拉 —— 宁可报错也不 fail-open
        OrgCollege college = selectExisting(collegeId);
        if (college == null)return R.fail("查询失败，没有此学院");

        List<CollegeDeanOptionVo> options = new ArrayList<>(collegeMapper.selectDeanOptions(collegeId));
        appendBoundDean(options, college);
        return R.ok(options);
    }

    /**
     * 把该学院当前已填的学院管理员账号兜底并进候选
     *
     * 候选口径是「已授 college_admin 角色、且属于本学院的账号」，但历史数据的 dean_user_id
     * 可能指向已被改绑到别的学院的账号、已停用账号、角色被调整过的账号，甚至已被删掉的用户ID。
     * 只按候选口径下发会让这些学院的下拉框显示空白（或直接显示一串数字ID），所以把当前值单独补回来。
     *
     * 补回来的行不满足候选口径（按定义它就不在候选里），需要前端配合：置灰或标注即可，
     * 不要因为它在列表里就当作可选的目标账号。
     *
     * @param options  候选列表，本方法在其中原地追加
     * @param college  学院（调用方已确认存在且未删除），deanUserId 为空时不做兜底
     */
    private void appendBoundDean(List<CollegeDeanOptionVo> options, OrgCollege college) {
        if (college.getDeanUserId() == null)return;

        Long boundUserId = college.getDeanUserId();
        for (CollegeDeanOptionVo option : options) {
            if (boundUserId.equals(option.getUserId()))return;
        }
        // selectUserById 的 SQL 只有 where user_id = ?，不过滤 del_flag，软删用户照样查得出来，
        // 这里不额外判——已删用户照样补进去，正是为了不让下拉框空白；返回 null 说明该 ID 根本没有对应账号
        SysUser user = sysUserService.selectUserById(boundUserId);
        if (user == null) {
            log.warn("学院当前绑定的学院管理员账号不存在，下拉候选补不回来：collegeId={}, deanUserId={}",
                    college.getCollegeId(), boundUserId);
            return;
        }
        CollegeDeanOptionVo option = new CollegeDeanOptionVo();
        option.setUserId(user.getUserId());
        option.setNickName(StringUtils.isEmpty(user.getNickName()) ? user.getUserName() : user.getNickName());
        option.setUserName(user.getUserName());
        option.setStatus(user.getStatus());
        options.add(option);
        log.debug("学院管理员下拉已兜底补入当前绑定：collegeId={}, deanUserId={}", college.getCollegeId(), boundUserId);
    }

    /**
     * 按ID查询未删除的学院
     *
     * @param collegeId 学院ID
     * @return 学院，不存在或已删除返回 null
     */
    private OrgCollege selectExisting(Long collegeId) {
        if (collegeId == null)return null;
        return collegeMapper.selectOne(new LambdaQueryWrapper<OrgCollege>()
                .eq(OrgCollege::getCollegeId, collegeId)
                .eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 学院字段校验
     *
     * 只做与库内数据相关的校验；必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param college 学院
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateCollege(OrgCollege college) {
        if (college == null)return "学院不能为空";
        if (StringUtils.isEmpty(college.getCollegeCode()))return "学院编码不能为空";
        if (StringUtils.isEmpty(college.getCollegeName()))return "学院名称不能为空";
        if (college.getCollegeName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("学院名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        return null;
    }

    /**
     * 新增时解析并回填学院映射的若依部门
     *
     * 两种来源：
     * 1. 前端传了 deptId —— 沿用（部门管理里已建好的人工部门），只校验存在且未删除；
     * 2. 前端没传（null 或 0）—— 后端自动建一个同名部门并回填 dept_id，
     *    这样新建学院会立刻出现在若依部门树里，而不是像以前那样只在 org_college 里有行。
     *
     * 自动建的部门恒为「正常」状态、不跟随学院 status：学院停用/启用不同步部门状态，
     * 否则会变成一次性快照、之后永远对不上（本接口只在改名时同步部门名）。
     *
     * @param college 待新增的学院（已通过字段校验），成功时其 deptId 被回填
     * @return 失败原因，通过返回 null
     */
    private String resolveDeptOnCreate(OrgCollege college) {
        Long deptId = college.getDeptId();
        if (deptId != null && deptId != 0L)return validateLinkedDept(deptId);

        String deptName = college.getCollegeName();
        if (deptName.length() > DEPT_NAME_MAX_LENGTH)
            return StringUtils.format("学院名称超过 {} 个字符，无法自动创建同名部门；请先在「部门管理」建好部门，再回来指定映射部门",
                    DEPT_NAME_MAX_LENGTH);

        SysDept parent = sysDeptService.selectDeptById(COLLEGE_DEPT_PARENT_ID);
        if (parent == null)
            return StringUtils.format("若依部门根节点不存在，无法自动创建部门：deptId={}", COLLEGE_DEPT_PARENT_ID);

        SysDept dept = new SysDept();
        dept.setParentId(COLLEGE_DEPT_PARENT_ID);
        dept.setDeptName(deptName);
        dept.setOrderNum(college.getSortNo());
        dept.setStatus(STATUS_NORMAL);
        dept.setCreateBy(currentUsername());

        // ancestors 由 insertDept 内部按 parentId 取父节点拼好，不用自己算；
        // 重名校验则相反——它写在 SysDeptController 里，绕过 Controller 直接调 service 会漏掉，得自己补
        if (!sysDeptService.checkDeptNameUnique(dept))
            return StringUtils.format("部门名已存在，无法自动创建映射部门：{}；请先在「部门管理」处理重名", deptName);

        sysDeptService.insertDept(dept);
        // 取不回主键就宁可整体失败：insertDept 靠 useGeneratedKeys 回填 deptId，
        // 一旦失效会静默留下「部门建了、学院 dept_id 还是空」的半截状态，正是本次要修的问题本身。
        // 抛异常（而非 return R.fail）才能触发 @Transactional 回滚，把刚建的部门一并撤销。
        if (dept.getDeptId() == null)
            throw new ServiceException("自动创建部门后未能取回 deptId，学院未创建（已回滚）");
        college.setDeptId(dept.getDeptId());
        log.info("已联动创建若依部门：deptId={}, deptName={}, collegeCode={}",
                dept.getDeptId(), deptName, college.getCollegeCode());
        return null;
    }

    /**
     * 校验前端指定的映射部门：必须存在且未删除
     *
     * 若依的 selectDeptById 只按 dept_id 查，不过滤 del_flag，所以删除态要自己判。
     *
     * @param deptId 部门ID
     * @return 失败原因，通过返回 null
     */
    private String validateLinkedDept(Long deptId) {
        SysDept dept = sysDeptService.selectDeptById(deptId);
        if (dept == null || DEL_FLAG_DELETED.equals(dept.getDelFlag()))
            return StringUtils.format("映射的若依部门不存在或已删除：deptId={}", deptId);
        return null;
    }

    /**
     * 学院改名时同步部门名
     *
     * 只在「部门当前名 == 学院改前名」时才改。这个判据同时覆盖自动联动出来的部门
     * 和人工恰好建的同名部门，而人工建的、名字与学院不同的部门不会被误改——
     * 那些部门可能承载着别人的数据权限，不该跟着学院一起改名。
     *
     * @param existing      改前的学院
     * @param effectiveDeptId 改后生效的部门ID（Update 里可能改挂到别的部门）
     * @param newName       改后的学院名
     * @return 失败原因，通过返回 null（含「无需同步」的情况）
     */
    private String syncDeptName(OrgCollege existing, Long effectiveDeptId, String newName) {
        if (effectiveDeptId == null)return null;
        if (StringUtils.equals(newName, existing.getCollegeName()))return null;

        SysDept dept = sysDeptService.selectDeptById(effectiveDeptId);
        // 部门已不存在，或名字对不上（不是跟着本学院联动出来的），都不动它
        if (dept == null || DEL_FLAG_DELETED.equals(dept.getDelFlag()))return null;
        if (!StringUtils.equals(dept.getDeptName(), existing.getCollegeName()))return null;

        if (newName.length() > DEPT_NAME_MAX_LENGTH)
            return StringUtils.format("学院名称超过 {} 个字符，无法同步映射部门名；请先在「部门管理」手动改部门名",
                    DEPT_NAME_MAX_LENGTH);

        // 重名校验要带上 parentId 与自身 deptId：前者决定比对范围，后者让「和自己重名」不误判
        SysDept probe = new SysDept();
        probe.setDeptId(dept.getDeptId());
        probe.setParentId(dept.getParentId());
        probe.setDeptName(newName);
        if (!sysDeptService.checkDeptNameUnique(probe))
            return StringUtils.format("部门名已存在，无法同步映射部门名：{}", newName);

        // 只传 deptId + deptName：parentId 留 null，避开 updateDept 里重算 ancestors
        // 和「父级部门状态联动」那两个分支，本次只改名，不碰结构
        SysDept rename = new SysDept();
        rename.setDeptId(dept.getDeptId());
        rename.setDeptName(newName);
        rename.setUpdateBy(currentUsername());
        sysDeptService.updateDept(rename);
        log.info("已同步若依部门名：deptId={}, {} -> {}", dept.getDeptId(), existing.getCollegeName(), newName);
        return null;
    }

    /**
     * 取当前登录用户名
     *
     * @return 登录名；无登录上下文（定时任务等）时兜底 "system"
     */
    private String currentUsername() {
        try {
            return SecurityUtils.getUsername();
        } catch (Exception e) {
            log.debug("无登录上下文，建部门/改名操作人记为 {}", SYSTEM_OPERATOR, e);
            return SYSTEM_OPERATOR;
        }
    }
}
