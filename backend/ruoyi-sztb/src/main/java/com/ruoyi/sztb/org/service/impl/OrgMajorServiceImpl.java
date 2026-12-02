package com.ruoyi.sztb.org.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendPointVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.org.domain.create.OrgMajorCreate;
import com.ruoyi.sztb.org.domain.entity.OrgCollege;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.query.OrgMajorQuery;
import com.ruoyi.sztb.org.domain.update.OrgMajorUpdate;
import com.ruoyi.sztb.org.domain.vo.MajorOptionVo;
import com.ruoyi.sztb.org.domain.vo.OrgMajorVo;
import com.ruoyi.sztb.org.mapper.OrgCollegeMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.org.mapping.OrgMajorMapping;
import com.ruoyi.sztb.org.service.IOrgMajorService;
import com.ruoyi.sztb.batch.domain.entity.EvalBatchMajor;
import com.ruoyi.sztb.batch.mapper.EvalBatchMajorMapper;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import com.ruoyi.sztb.fill.mapper.EvalSubmissionMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalVerdict;
import com.ruoyi.sztb.snapshot.mapper.EvalVerdictMapper;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendPointVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;
import com.ruoyi.sztb.support.service.IUserMajorBindService;

/**
 * 专业档案服务实现
 *
 * 全校专业主档案（46 个建档 / 41 个参评）；评审对象、清单条目归属均引用本表。
 * major_status（在招/暂停/撤销）与 eval_flag（是否参评）语义分离——暂停招生专业可建档不参评（T01-2）。
 *
 * @author ocy
 */
@Service
public class OrgMajorServiceImpl implements IOrgMajorService {

    private static final Logger log = LoggerFactory.getLogger(OrgMajorServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 默认专业状态：在招 */
    private static final String MAJOR_STATUS_ACTIVE = "active";

    /** 默认参评标记：参与 */
    private static final String EVAL_FLAG_YES = "1";

    /** 默认新设标记：否 */
    private static final String IS_NEW_FLAG_NO = "0";

    /** 默认排序号 */
    private static final int SORT_NO_DEFAULT = 0;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_MAJOR = "org_major";

    /** 招生图页面编码（dim_indicator.page_code），与 ChartServiceImpl 的招生图口径一致 */
    private static final String PAGE_ENROLL = "P07";

    /** 招生计划数指标编码 */
    private static final String IND_ENROLL_PLAN = "enroll.planCount";

    /** 招生计划完成率指标编码 */
    private static final String IND_ENROLL_COMPLETE = "enroll.completeRate";

    /** 名称列长度上限（major_name varchar(100)） */
    private static final int NAME_MAX_LENGTH = 100;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private OrgMajorMapper majorMapper;

    @Autowired
    private OrgCollegeMapper collegeMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    /** 导入指标趋势服务（模块 03）：招生计划完成率的数据源，A 线内部跨包（fill 渲染招生图已有同方向先例） */
    @Autowired
    private IImpRowDataService impRowDataService;

    /** 行级可见范围判定：只用于下拉候选，台账列表（pageQuery）刻意不收窄，见该类注释 */
    @Autowired
    private OrgPermissionSupport orgPermissionSupport;

    /** 专业换学院时联动绑定账号的「学院」副本（模块 01 → sys_user_ext / sys_user 的唯一写口） */
    @Autowired
    private IUserMajorBindService userMajorBindService;

    /** 册子 mapper（模块 04）：专业换学院时联动 eval_submission.college_id 冗余副本 */
    @Autowired
    private EvalSubmissionMapper fillSubmissionMapper;

    /** 批次参评范围 mapper（模块 02）：专业换学院时联动 eval_batch_major.college_id 冗余副本 */
    @Autowired
    private EvalBatchMajorMapper evalBatchMajorMapper;

    /** 审定记录 mapper（模块 06 / B 线）：专业换学院时联动 eval_verdict.college_id 冗余副本 */
    @Autowired
    private EvalVerdictMapper evalVerdictMapper;

    @Override
    public TableDataInfo<OrgMajorVo> pageQuery(OrgMajorQuery query) {
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getMajorCode()), OrgMajor::getMajorCode, query.getMajorCode());
        lqw.like(StringUtils.isNotEmpty(query.getMajorName()), OrgMajor::getMajorName, query.getMajorName());
        lqw.eq(query.getCollegeId() != null, OrgMajor::getCollegeId, query.getCollegeId());
        lqw.eq(StringUtils.isNotEmpty(query.getMajorStatus()), OrgMajor::getMajorStatus, query.getMajorStatus());
        lqw.eq(StringUtils.isNotEmpty(query.getEvalFlag()), OrgMajor::getEvalFlag, query.getEvalFlag());
        lqw.orderByAsc(OrgMajor::getSortNo);
        lqw.orderByAsc(OrgMajor::getMajorId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<OrgMajor> list = majorMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<OrgMajorVo> orgMajorVos = OrgMajorMapping.INSTANCE.to(list);
        fillEnrollSummary(orgMajorVos);
        TableDataInfo<OrgMajorVo> table = new TableDataInfo<>(orgMajorVos , total);
        return table;
    }

    @Override
    public R<List<MajorOptionVo>> majorOptions() {
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        // 行级收窄只加在这里：pageQuery 是全仓的专业名称字典，收窄会让
        // 能力点页 / 课程页里别院专业的名称退化成裸数字（见 OrgPermissionSupport 类注释）
        orgPermissionSupport.applyMajorScope(lqw);
        // 与台账列表同序，下拉里的先后顺序不至于和列表页对不上
        lqw.orderByAsc(OrgMajor::getSortNo);
        lqw.orderByAsc(OrgMajor::getMajorId);
        return R.ok(OrgMajorMapping.INSTANCE.toOptions(majorMapper.selectList(lqw)));
    }

    @Override
    public R<OrgMajorVo> detail(Long majorId) {
        if (majorId == null)return R.fail("查询失败，专业ID不能为空");
        OrgMajor major = selectExisting(majorId);
        if (major == null)return R.fail("查询失败，没有此专业");
        return R.ok(OrgMajorMapping.INSTANCE.to(major));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(OrgMajorCreate create) {
        OrgMajor major = OrgMajorMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        major.setMajorId(null);
        major.setMajorCode(StringUtils.trim(major.getMajorCode()));
        if (StringUtils.isEmpty(major.getMajorStatus()))major.setMajorStatus(MAJOR_STATUS_ACTIVE);
        if (StringUtils.isEmpty(major.getEvalFlag()))major.setEvalFlag(EVAL_FLAG_YES);
        if (StringUtils.isEmpty(major.getIsNewFlag()))major.setIsNewFlag(IS_NEW_FLAG_NO);
        if (StringUtils.isEmpty(major.getStatus()))major.setStatus(STATUS_NORMAL);
        if (major.getSortNo() == null)major.setSortNo(SORT_NO_DEFAULT);
        major.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateMajor(major);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 专业编码全局唯一（uk_major_code，含已逻辑删除的行）
        if (majorMapper.countByCode(major.getMajorCode()) > 0)
            return R.fail(StringUtils.format("新增失败，专业编码已存在：{}", major.getMajorCode()));

        boolean save = majorMapper.insert(major) > 0;
        if (!save)throw new ServiceException("新增专业失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.MAJOR_ADD, BIZ_TYPE_MAJOR,
                major.getMajorId(), major.getMajorCode(), null, major, false);
        log.info("专业已新增：majorId={}, majorCode={}", major.getMajorId(), major.getMajorCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateMajor(OrgMajorUpdate update) {
        OrgMajor existing = selectExisting(update.getMajorId());
        if (existing == null)return R.fail("编辑失败，没有此专业");
        // 国家专业目录编码不可修改（对外标识）
        if (StringUtils.isNotEmpty(update.getMajorCode())
                && !update.getMajorCode().equals(existing.getMajorCode()))
            return R.fail("编辑失败，专业编码不允许修改，如需变更请新建专业");

        OrgMajor major = OrgMajorMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值，delFlag 不通过本接口改动（字段不在 Update 中，天然为 null）
        major.setMajorCode(existing.getMajorCode());
        if (StringUtils.isEmpty(major.getMajorName()))major.setMajorName(existing.getMajorName());
        if (major.getCollegeId() == null)major.setCollegeId(existing.getCollegeId());

        String invalid = validateMajor(major);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // 换学院要在写之前判定：updateById 之后 existing 与 major 分不出谁变了
        boolean collegeChanged = !Objects.equals(existing.getCollegeId(), major.getCollegeId());

        boolean edit = majorMapper.updateById(major) > 0;
        if (!edit)throw new ServiceException("编辑专业失败");

        // 专业换学院 → 联动它名下绑定账号的「学院」副本（同事务，失败一并回滚）
        // 为什么必须联动：sys_user_ext.college_id 是 org_major.college_id 的冗余副本，
        // 由 UserMajorBindServiceImpl 在绑定那一刻写对一次；此后专业换学院它不会自己变，
        // 库上无外键无 CHECK 兜底，唯一暴露点是「用户与角色总览页」会一直显示负责人还在原学院。
        if (collegeChanged)
        {
            userMajorBindService.syncMajorCollege(major.getMajorId(), existing.getCollegeId(), major.getCollegeId());
            syncMajorCollegeCopies(major.getMajorId(), major.getCollegeId());
        }

        OrgMajor updated = selectExisting(update.getMajorId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.MAJOR_EDIT, BIZ_TYPE_MAJOR,
                major.getMajorId(), existing.getMajorCode(), existing, updated, false);
        log.info("专业已编辑：majorId={}, majorCode={}", major.getMajorId(), major.getMajorCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteMajor(Long majorId) {
        OrgMajor existing = selectExisting(majorId);
        if (existing == null)return R.fail("删除失败，没有此专业");

        // 防孤儿：已进入批次参评范围的专业不允许删除
        long batchCount = majorMapper.countBatchMajor(majorId);
        if (batchCount > 0)
            return R.fail(StringUtils.format(
                    "删除失败，该专业已被 {} 个批次纳入参评范围，不允许删除；如需退出评审请调整参评标记", batchCount));

        OrgMajor major = new OrgMajor();
        major.setMajorId(majorId);
        major.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = majorMapper.updateById(major) > 0;
        if (!remove)throw new ServiceException("删除专业失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.MAJOR_DELETE, BIZ_TYPE_MAJOR,
                majorId, existing.getMajorCode(), existing, null, false);
        log.info("专业已逻辑删除：majorId={}, majorCode={}", majorId, existing.getMajorCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 专业换学院 → 把三处冗余 college_id 副本整批跟上（eval_submission / eval_batch_major / eval_verdict）
     *
     * <p>这三列的 schema 注释都写明「学院台账过滤 / 行级权限」，是 {@code org_major.college_id}
     * 的冗余副本，生成时自专业档案冗余下来、此后专业换学院不会自己变。若不跟着改，会出现
     * 「台账按 org_major 过滤看得到专业、画像/四图一表按 eval_submission 过滤拉不到册子」的割裂
     * —— 甲方 2026-10-25 反馈的正是这个现象（专业 1 移院后 14 行册子仍挂旧学院，新学院管理员画像空白）。
     *
     * <p>口径与 {@code IUserMajorBindService#syncMajorCollege} 同向：<b>跟现在学院（全量同步）</b>，
     * 不区分册子/范围/审定的生成时间。条件里必须带 isNull：{@code college_id <> ?} 在三值逻辑下匹配不到
     * NULL，漏掉会让「副本本来就是空的」脏行永远补不上。不写 update_by/update_time：
     * 派生副本的批量修正，不盖「谁最后一次改了这本册子」。
     *
     * <p>eval_verdict 属模块 06（B 线 yly）：其生成路径本就从 {@code org_major} 重取学院
     * （见 {@code EvalVerdictServiceImpl#generateVerdict}），新行天然正确，这里只需把历史行整批跟上。
     *
     * @param majorId      专业ID
     * @param newCollegeId 变更后的学院ID
     */
    private void syncMajorCollegeCopies(Long majorId, Long newCollegeId)
    {
        int subChanged = fillSubmissionMapper.update(null, Wrappers.<EvalSubmission>lambdaUpdate()
                .set(EvalSubmission::getCollegeId, newCollegeId)
                .eq(EvalSubmission::getMajorId, majorId)
                .and(w -> w.ne(EvalSubmission::getCollegeId, newCollegeId)
                        .or().isNull(EvalSubmission::getCollegeId)));

        int batchMajorChanged = evalBatchMajorMapper.update(null, Wrappers.<EvalBatchMajor>lambdaUpdate()
                .set(EvalBatchMajor::getCollegeId, newCollegeId)
                .eq(EvalBatchMajor::getMajorId, majorId)
                .and(w -> w.ne(EvalBatchMajor::getCollegeId, newCollegeId)
                        .or().isNull(EvalBatchMajor::getCollegeId)));

        int verdictChanged = evalVerdictMapper.update(null, Wrappers.<EvalVerdict>lambdaUpdate()
                .set(EvalVerdict::getCollegeId, newCollegeId)
                .eq(EvalVerdict::getMajorId, majorId)
                .and(w -> w.ne(EvalVerdict::getCollegeId, newCollegeId)
                        .or().isNull(EvalVerdict::getCollegeId)));

        log.info("专业换学院联动冗余副本：majorId={}, collegeId={}, 册子改 {} 行, 批次范围改 {} 行, 审定改 {} 行",
                majorId, newCollegeId, subChanged, batchMajorChanged, verdictChanged);
    }

    /**
     * 给专业列表补招生计划完成率（P07 招生图数据，模块 03 导入）
     *
     * 前端台账卡片要展示「招生计划 / 完成率」；数据源不是模块 04 填报，而是教务处
     * 经模块 03 导入的指标行（enroll.planCount / enroll.completeRate，imp_row_data 长表）。
     * 批量取当页专业的 P07 趋势（指标一次查询 + 行数据一次 IN 查询），完成率取与
     * 计划数同一年份的数据点，口径与招生图渲染（ChartServiceImpl）对齐。
     *
     * @param vos 当页专业 VO（原地补 enrollPlanCount / enrollCompleteRate / enrollDataYear）
     */
    private void fillEnrollSummary(List<OrgMajorVo> vos) {
        if (vos == null || vos.isEmpty())return;
        List<Long> majorIds = vos.stream().map(OrgMajorVo::getMajorId)
                .filter(Objects::nonNull).collect(Collectors.toList());
        if (majorIds.isEmpty())return;
        Map<Long, List<ImpTrendVo>> trends = impRowDataService.trendSeriesBatch(majorIds, PAGE_ENROLL, null);
        for (OrgMajorVo vo : vos) {
            List<ImpTrendVo> series = trends.get(vo.getMajorId());
            if (series == null || series.isEmpty())continue;
            ImpTrendVo plan = null;
            ImpTrendVo rate = null;
            for (ImpTrendVo trend : series) {
                if (IND_ENROLL_PLAN.equals(trend.getIndicatorCode()))plan = trend;
                else if (IND_ENROLL_COMPLETE.equals(trend.getIndicatorCode()))rate = trend;
            }
            // 没有计划数就没有可展示的年份锚点（完成率单独存在也不展示，避免两列年份对不上）
            if (plan == null || plan.getPoints().isEmpty())continue;
            ImpTrendPointVo latest = plan.getPoints().get(plan.getPoints().size() - 1);
            vo.setEnrollPlanCount(latest.getValueNum());
            vo.setEnrollDataYear(latest.getDataYear());
            if (rate != null && latest.getDataYear() != null) {
                rate.getPoints().stream()
                        .filter(p -> latest.getDataYear().equals(p.getDataYear()))
                        .findFirst()
                        .ifPresent(p -> vo.setEnrollCompleteRate(p.getValueNum()));
            }
        }
    }

    /**
     * 按ID查询未删除的专业
     *
     * @param majorId 专业ID
     * @return 专业，不存在或已删除返回 null
     */
    private OrgMajor selectExisting(Long majorId) {
        if (majorId == null)return null;
        return majorMapper.selectOne(new LambdaQueryWrapper<OrgMajor>()
                .eq(OrgMajor::getMajorId, majorId)
                .eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 专业字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、字典、枚举取值）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param major 专业
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateMajor(OrgMajor major) {
        if (major == null)return "专业不能为空";
        if (StringUtils.isEmpty(major.getMajorCode()))return "专业编码不能为空";
        if (StringUtils.isEmpty(major.getMajorName()))return "专业名称不能为空";
        if (major.getMajorName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("专业名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        if (major.getCollegeId() == null)return "所属学院不能为空";
        // 逻辑外键：学院必须存在（不建物理外键，由服务层校验）
        Long collegeExists = collegeMapper.selectCount(Wrappers.<OrgCollege>lambdaQuery()
                .eq(OrgCollege::getCollegeId, major.getCollegeId())
                .eq(OrgCollege::getDelFlag, DEL_FLAG_NORMAL));
        if (collegeExists == null || collegeExists == 0)
            return StringUtils.format("所属学院不存在或已删除：{}", major.getCollegeId());
        if (StringUtils.isNotEmpty(major.getMajorStatus())
                && sztbDictMapper.existsDictValue(SztbDictTypes.MAJOR_STATUS, major.getMajorStatus()) == null)
            return StringUtils.format("专业状态非法：{}", major.getMajorStatus());
        if (StringUtils.isNotEmpty(major.getDegreeType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DEGREE_TYPE, major.getDegreeType()) == null)
            return StringUtils.format("学位类型非法：{}", major.getDegreeType());
        if (StringUtils.isNotEmpty(major.getEvalFlag()) && !"0".equals(major.getEvalFlag())
                && !"1".equals(major.getEvalFlag()))
            return StringUtils.format("参评标记非法：{}（仅允许 0 或 1）", major.getEvalFlag());
        return null;
    }
}
