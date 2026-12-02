package com.ruoyi.sztb.org.service.impl;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.PageInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.github.pagehelper.Page;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.SecurityUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.org.domain.create.DimChainApplyCreate;
import com.ruoyi.sztb.org.domain.entity.DimChainApply;
import com.ruoyi.sztb.org.domain.entity.DimChainLink;
import com.ruoyi.sztb.org.domain.entity.DimGbIndustry;
import com.ruoyi.sztb.org.domain.entity.DimIndustryChain;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.query.DimChainApplyQuery;
import com.ruoyi.sztb.org.domain.update.DimChainApplyUpdate;
import com.ruoyi.sztb.org.domain.vo.DimChainApplyVo;
import com.ruoyi.sztb.org.mapper.DimChainApplyMapper;
import com.ruoyi.sztb.org.mapper.DimChainLinkMapper;
import com.ruoyi.sztb.org.mapper.DimGbIndustryMapper;
import com.ruoyi.sztb.org.mapper.DimIndustryChainMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.org.mapping.DimChainApplyMapping;
import com.ruoyi.sztb.org.service.IDimChainApplyService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.page.PageSupport;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 产业链新增申请单服务实现
 *
 * T01-3 / BR-CHAIN-03：专业发起 → 教务处审批 → 通过后同一事务内落地
 * dim_industry_chain 一行 + dim_chain_link 环节行，回填 created_chain_id。
 *
 * 删除为逻辑删除（del_flag=2）：列表查询与所有写操作取数均只认未删除行，
 * 已删除的申请单不可再被审批、修改。
 *
 * <p><b>行级收窄（2026-09-29 随 103 授权补）</b>：申请单是本模块唯一的
 * <b>有归属的单据</b>（其余 9 个资源是全校公用主数据，表里没有归属列，本就无从收窄）。
 * 原先 7 个端点全部自陈「行级：无收窄」，当时无人可达；把菜单 2208 授给 103
 * 专业负责人之后前端就会接上，那批口子会同时对外可见，所以与授权同批补。
 * 口径与模块 03 的 {@code ImpPermissionSupport} 一致：
 * <ul>
 *   <li><b>专业负责人</b>（{@code sys_user_ext.major_id} 非空）：只看本专业的申请单，
 *       且不得以别的专业名义提报 —— 否则改个 {@code applyMajorId} 就能替别专业建链。</li>
 *   <li><b>学院管理员</b>（只有 {@code college_id}）：只看本院专业发起的。申请单没有
 *       {@code college_id} 直列，要经 {@code org_major.college_id} 绕一层。</li>
 *   <li><b>教务处 / 校领导 / 超管</b>：两个绑定都为空 → 不受限（审批方要看得见全校）。</li>
 *   <li><b>归属复核排在状态校验之前</b>：与模块 04 同一条口径 —— 反过来的话，
 *      别人拿两个不存在的 ID 试探，能靠报错文案分辨出「这单存在还是不存在、批没批过」。</li>
 * </ul>
 *
 * <p><b>不抽公共类</b>：范围解析这三行（读 {@code sys_user_ext}）在
 * {@code FillPermissionSupport} 与 {@code ImpPermissionSupport} 里各有一份，
 * 是团队刻意保留的重复（见 {@code ImpPermissionSupport} 文件头：抽公共类要动那两份
 * 已过运行期验证的代码）。本类同理写成私有方法而不另开 {@code *PermissionSupport}
 * —— 那两份独立成类是因为要被多个类共用（台账 / 详情 / 初审），本模块的 7 个调用点
 * 全在同一个类里，独立成类只会多一个文件。
 *
 * @author ocy
 */
@Service
public class DimChainApplyServiceImpl implements IDimChainApplyService {

    private static final Logger log = LoggerFactory.getLogger(DimChainApplyServiceImpl.class);

    /** 审批状态：待审 */
    private static final String APPLY_STATUS_PENDING = "pending";

    /** 审批状态：已入库 */
    private static final String APPLY_STATUS_APPROVED = "approved";

    /** 审批状态：已驳回 */
    private static final String APPLY_STATUS_REJECTED = "rejected";

    /** 链属性：一般 */
    private static final String CHAIN_ATTR_NORMAL = "normal";

    /** 链状态：生效 */
    private static final String CHAIN_STATUS_ACTIVE = "active";

    /** 链来源：专业提报 */
    private static final String CHAIN_SOURCE_MAJOR_APPLY = "major_apply";

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 链编码前缀 */
    private static final String CODE_PREFIX = "IC-";

    /** 自动生成编码时的最大尝试次数 */
    private static final int CODE_GENERATE_MAX_TRY = 1000;

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_APPLY = "dim_chain_apply";

    /** 链名长度上限 */
    private static final int NAME_MAX_LENGTH = 100;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimChainApplyMapper chainApplyMapper;

    @Autowired
    private DimIndustryChainMapper chainMapper;

    @Autowired
    private DimChainLinkMapper chainLinkMapper;

    @Autowired
    private DimGbIndustryMapper gbIndustryMapper;

    @Autowired
    private OrgMajorMapper majorMapper;

    @Autowired
    private OrgNameMapper orgNameMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Autowired
    private ObjectMapper objectMapper;

    @Override
    public TableDataInfo<DimChainApplyVo> pageQuery(DimChainApplyQuery query) {
        LambdaQueryWrapper<DimChainApply> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimChainApply::getDelFlag, DEL_FLAG_NORMAL);
        lqw.eq(StringUtils.isNotEmpty(query.getApplyStatus()), DimChainApply::getApplyStatus, query.getApplyStatus());
        lqw.eq(query.getApplyMajorId() != null, DimChainApply::getApplyMajorId, query.getApplyMajorId());
        lqw.like(StringUtils.isNotEmpty(query.getChainName()), DimChainApply::getChainName, query.getChainName());
        // 行级收窄与前端传的 applyMajorId 是 AND 关系：专业负责人传别专业的ID也只会查出空
        // 分页参数先摘下：applyScope 内部要查两次库（用户→专业 / 用户→学院），
        // 会顶替下面那条列表查询吃掉 PageHelper 的 ThreadLocal，导致翻页数据恒定
        Page<?> pendingPage = PageSupport.detachPendingPage();
        applyScope(lqw);
        PageSupport.rearm(pendingPage);
        lqw.orderByDesc(DimChainApply::getApplyId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimChainApply> list = chainApplyMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimChainApplyVo> dimChainApplyVos = DimChainApplyMapping.INSTANCE.to(list);
        TableDataInfo<DimChainApplyVo> table = new TableDataInfo<>(dimChainApplyVos , total);
        return table;
    }

    @Override
    public R<DimChainApplyVo> detail(Long applyId) {
        if (applyId == null)return R.fail("查询失败，申请单ID不能为空");
        DimChainApply chainApply = selectExisting(applyId);
        if (chainApply == null)return R.fail("查询失败，没有此申请单");
        String noPermission = visibleError(chainApply);
        if (noPermission != null)return R.fail("查询失败，" + noPermission);
        return R.ok(DimChainApplyMapping.INSTANCE.to(chainApply));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimChainApplyCreate create) {
        DimChainApply chainApply = DimChainApplyMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        chainApply.setApplyId(null);
        // 审批相关字段一律由审批接口落地，新增时置空
        chainApply.setApplyStatus(APPLY_STATUS_PENDING);
        chainApply.setAuditUserId(null);
        chainApply.setAuditTime(null);
        chainApply.setAuditReason(null);
        chainApply.setCreatedChainId(null);
        chainApply.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateChainApply(chainApply);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        // 只能以自己的专业名义提报（专业负责人 / 学院管理员），教务处不受限
        String noPermission = submitError(chainApply.getApplyMajorId());
        if (noPermission != null)return R.fail("新增失败，" + noPermission);

        boolean save = chainApplyMapper.insert(chainApply) > 0;
        if (!save)throw new ServiceException("新增链申请单失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_APPLY_ADD, BIZ_TYPE_APPLY,
                chainApply.getApplyId(), chainApply.getChainName(), null, chainApply, false);
        log.info("链申请单已新增：applyId={}, chainName={}", chainApply.getApplyId(), chainApply.getChainName());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateChainApply(DimChainApplyUpdate update) {
        DimChainApply existing = selectExisting(update.getApplyId());
        if (existing == null)return R.fail("编辑失败，没有此申请单");
        // 归属复核排在状态校验之前：否则拿两个ID试探就能从报错文案分辨出单子是否存在、批没批过
        String noPermission = visibleError(existing);
        if (noPermission != null)return R.fail("编辑失败，" + noPermission);
        // 仅 pending 待审状态可修改
        if (!APPLY_STATUS_PENDING.equals(existing.getApplyStatus()))
            return R.fail(StringUtils.format("编辑失败，仅待审状态的申请单可修改，当前状态：{}", existing.getApplyStatus()));

        DimChainApply chainApply = DimChainApplyMapping.INSTANCE.to(update);
        // 部分更新：把校验必需字段按原值补齐后再校验
        if (StringUtils.isEmpty(chainApply.getChainName()))chainApply.setChainName(existing.getChainName());
        if (chainApply.getApplyMajorId() == null)chainApply.setApplyMajorId(existing.getApplyMajorId());
        if (chainApply.getApplyUserId() == null)chainApply.setApplyUserId(existing.getApplyUserId());
        // 审批相关字段不允许通过修改接口改动
        chainApply.setApplyStatus(null);
        chainApply.setAuditUserId(null);
        chainApply.setAuditTime(null);
        chainApply.setAuditReason(null);
        chainApply.setCreatedChainId(null);

        String invalid = validateChainApply(chainApply);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // 与新增同口径：改单也不许把申请单转到别的专业名下（转出去自己就再也看不见了）
        String noSubmitPermission = submitError(chainApply.getApplyMajorId());
        if (noSubmitPermission != null)return R.fail("编辑失败，" + noSubmitPermission);

        boolean edit = chainApplyMapper.updateById(chainApply) > 0;
        if (!edit)throw new ServiceException("编辑链申请单失败");

        DimChainApply updated = selectExisting(update.getApplyId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_APPLY_EDIT, BIZ_TYPE_APPLY,
                chainApply.getApplyId(), existing.getChainName(), existing, updated, false);
        log.info("链申请单已编辑：applyId={}, chainName={}", chainApply.getApplyId(), chainApply.getChainName());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteChainApply(Long applyId) {
        DimChainApply existing = selectExisting(applyId);
        if (existing == null)return R.fail("删除失败，没有此申请单");
        // 归属复核排在状态校验之前（同上）
        String noPermission = visibleError(existing);
        if (noPermission != null)return R.fail("删除失败，" + noPermission);
        // 仅 pending 待审状态可删除
        if (!APPLY_STATUS_PENDING.equals(existing.getApplyStatus()))
            return R.fail(StringUtils.format("删除失败，仅待审状态的申请单可删除，当前状态：{}", existing.getApplyStatus()));

        DimChainApply chainApply = new DimChainApply();
        chainApply.setApplyId(applyId);
        chainApply.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = chainApplyMapper.updateById(chainApply) > 0;
        if (!remove)throw new ServiceException("删除链申请单失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_APPLY_DELETE, BIZ_TYPE_APPLY,
                applyId, existing.getChainName(), existing, null, false);
        log.info("链申请单已逻辑删除：applyId={}, chainName={}", applyId, existing.getChainName());
        return R.to(remove, null, ACTION_DELETE);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> approveChainApply(Long applyId, Long auditUserId, String reason) {
        DimChainApply existing = selectExisting(applyId);
        if (existing == null)return R.fail("审批失败，没有此申请单");
        // 归属复核排在状态校验之前（同上）：学院管理员不得审批外院的申请单
        String noPermission = visibleError(existing);
        if (noPermission != null)return R.fail("审批失败，" + noPermission);
        if (!APPLY_STATUS_PENDING.equals(existing.getApplyStatus()))
            return R.fail(StringUtils.format("审批失败，该申请单已处理，当前状态：{}", existing.getApplyStatus()));
        if (existing.getGbId() == null || StringUtils.isEmpty(existing.getGbCode()))
            return R.fail("审批失败，拟挂行业不能为空，请先补充申请单的行业信息");
        DimGbIndustry gb = gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                .eq(DimGbIndustry::getGbId, existing.getGbId())
                .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
        if (gb == null)
            return R.fail(StringUtils.format("审批失败，拟挂行业不存在：{}", existing.getGbId()));

        // 解析拟建环节序列，至少 1 条
        List<Map<String, Object>> links;
        try {
            links = parseLinksJson(existing.getLinksJson());
        } catch (ServiceException e) {
            return R.fail("审批失败，" + e.getMessage());
        }
        if (links.isEmpty())return R.fail("审批失败，拟建环节序列不能为空，请至少填写 1 个环节");

        // 链名+行业代码联合唯一（BR-CHAIN-01，与直接新增链同口径）
        if (chainMapper.countByNameGb(StringUtils.trim(existing.getChainName()), existing.getGbCode()) > 0)
            return R.fail(StringUtils.format("审批失败，同行业下已存在同名产业链：{}/{}，请驳回该申请",
                    existing.getChainName(), existing.getGbCode()));

        // 1. 落地产业链主表
        DimIndustryChain chain = new DimIndustryChain();
        chain.setChainCode(generateChainCode());
        chain.setChainName(existing.getChainName());
        chain.setGbId(existing.getGbId());
        chain.setGbCode(existing.getGbCode());
        chain.setChainAttr(CHAIN_ATTR_NORMAL);
        chain.setChainStatus(CHAIN_STATUS_ACTIVE);
        chain.setSourceType(CHAIN_SOURCE_MAJOR_APPLY);
        chain.setLinkCount(links.size());
        chain.setMajorCount(0);
        chain.setDelFlag(DEL_FLAG_NORMAL);
        chainMapper.insert(chain);
        log.info("链申请单审批落地产业链：chainId={}, chainCode={}", chain.getChainId(), chain.getChainCode());

        // 2. 落地环节序列
        for (Map<String, Object> link : links)
        {
            DimChainLink chainLink = new DimChainLink();
            chainLink.setChainId(chain.getChainId());
            chainLink.setLinkCode(String.valueOf(link.get("link_code")));
            chainLink.setLinkName(String.valueOf(link.get("link_name")));
            Object order = link.get("link_order");
            chainLink.setLinkOrder(order == null ? 0 : Integer.parseInt(String.valueOf(order)));
            // 链段层级可选：申请单没写就留空（未配置），岗位图渲染时自行兜底
            Object stage = link.get("stage_level");
            chainLink.setStageLevel(stage == null ? null : String.valueOf(stage));
            chainLink.setStatus(STATUS_NORMAL);
            chainLink.setDelFlag(DEL_FLAG_NORMAL);
            chainLinkMapper.insert(chainLink);
        }

        // 3. 回填申请单
        DimChainApply update = new DimChainApply();
        update.setApplyId(applyId);
        update.setApplyStatus(APPLY_STATUS_APPROVED);
        update.setAuditUserId(auditUserId);
        update.setAuditTime(new Date());
        update.setAuditReason(reason);
        update.setCreatedChainId(chain.getChainId());
        chainApplyMapper.updateById(update);

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_APPLY_AUDIT, BIZ_TYPE_APPLY,
                applyId, existing.getChainName(), existing, update, false);
        log.info("链申请单已审批通过：applyId={}, createdChainId={}", applyId, chain.getChainId());
        return R.ok(null, "审批通过");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> rejectChainApply(Long applyId, Long auditUserId, String reason) {
        DimChainApply existing = selectExisting(applyId);
        if (existing == null)return R.fail("审批失败，没有此申请单");
        // 归属复核排在状态校验之前（同上）
        String noPermission = visibleError(existing);
        if (noPermission != null)return R.fail("审批失败，" + noPermission);
        if (!APPLY_STATUS_PENDING.equals(existing.getApplyStatus()))
            return R.fail(StringUtils.format("审批失败，该申请单已处理，当前状态：{}", existing.getApplyStatus()));
        // 驳回理由必填
        if (StringUtils.isEmpty(reason))return R.fail("审批失败，驳回理由不能为空");

        DimChainApply update = new DimChainApply();
        update.setApplyId(applyId);
        update.setApplyStatus(APPLY_STATUS_REJECTED);
        update.setAuditUserId(auditUserId);
        update.setAuditTime(new Date());
        update.setAuditReason(reason);
        chainApplyMapper.updateById(update);

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CHAIN_APPLY_AUDIT, BIZ_TYPE_APPLY,
                applyId, existing.getChainName(), existing, update, false);
        log.info("链申请单已驳回：applyId={}, reason={}", applyId, reason);
        return R.ok(null, "审批驳回");
    }

    /**
     * 按ID查询未删除的申请单
     *
     * 审批/编辑/删除等写操作统一经由本方法取数，已删除（del_flag=2）的申请单
     * 一律视为不存在，不可再被审批或修改。
     *
     * @param applyId 申请单ID
     * @return 申请单，不存在或已删除返回 null
     */
    private DimChainApply selectExisting(Long applyId) {
        if (applyId == null)return null;
        return chainApplyMapper.selectOne(new LambdaQueryWrapper<DimChainApply>()
                .eq(DimChainApply::getApplyId, applyId)
                .eq(DimChainApply::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    // ---------------------------------------------------------------
    // 行级可见范围（口径见类注释；规则只有这一处）
    // ---------------------------------------------------------------

    /**
     * 当前用户的可见范围
     *
     * @param majorId 专业绑定，非空表示只看该专业发起的申请单
     * @param collegeId 学院绑定，非空（且专业为空）表示只看本院专业发起的
     * @param unrestricted 是否不受限（两个绑定都为空：教务处 / 校领导 / 超管）
     */
    private record Scope(Long majorId, Long collegeId, boolean unrestricted) {
        /** 是否只看某一个专业 */
        boolean byMajor() {
            return majorId != null;
        }

        /** 是否只看某一个学院 */
        boolean byCollege() {
            return majorId == null && collegeId != null;
        }
    }

    /**
     * 取当前登录用户的可见范围
     *
     * 取不到用户ID（未登录 / 系统调用）时返回受限范围（全 null 且非 unrestricted），
     * 调用方会加恒假条件 —— 宁可查不出数据，也不放开。
     *
     * @return 可见范围，永不返回 null
     */
    private Scope currentScope() {
        Long userId = currentUserId();
        if (userId == null) {
            log.warn("取不到当前登录用户，链申请单按不可见处理");
            return new Scope(null, null, false);
        }
        Long majorId = orgNameMapper.selectMajorIdByUserId(userId);
        Long collegeId = orgNameMapper.selectCollegeIdByUserId(userId);
        return new Scope(majorId, collegeId, majorId == null && collegeId == null);
    }

    /**
     * 取当前登录用户ID（无认证上下文时返回 null，不抛异常）
     */
    private Long currentUserId() {
        try
        {
            return SecurityUtils.getUserId();
        }
        catch (Exception e)
        {
            return null;
        }
    }

    /**
     * 把可见范围套到列表查询条件上
     *
     * 不受限不加条件；受限但归属解析不出来（异常态）时加恒假条件，查不出任何数据。
     *
     * @param lqw 查询条件
     */
    private void applyScope(LambdaQueryWrapper<DimChainApply> lqw) {
        Scope scope = currentScope();
        if (scope.unrestricted())return;
        if (scope.byMajor()) {
            lqw.eq(DimChainApply::getApplyMajorId, scope.majorId());
            return;
        }
        if (scope.byCollege()) {
            List<Long> majorIds = majorIdsOfCollege(scope.collegeId());
            // 空集合不能直接交给 in()：MyBatis-Plus 会生成 in ()，SQL 语法错
            if (majorIds.isEmpty()) {
                lqw.apply("1 = 0");
                return;
            }
            lqw.in(DimChainApply::getApplyMajorId, majorIds);
            return;
        }
        lqw.apply("1 = 0");
    }

    /**
     * 判断当前用户能否看到某张申请单（按ID直取的场景用：详情 / 编辑 / 删除 / 审批）
     *
     * @param chainApply 申请单
     * @return 不可见时返回中文原因，可见返回 null
     */
    private String visibleError(DimChainApply chainApply) {
        if (chainApply == null)return "没有此申请单";
        Scope scope = currentScope();
        if (scope.unrestricted())return null;
        if (scope.byMajor())
            return scope.majorId().equals(chainApply.getApplyMajorId()) ? null : "无权查看其他专业的申请单";
        if (scope.byCollege())
            return inMyCollege(chainApply.getApplyMajorId(), scope.collegeId()) ? null : "无权查看其他学院的申请单";
        return "无权查看该申请单";
    }

    /**
     * 判断当前用户能否以某个专业的名义提报/改单
     *
     * 收窄只挡「看」，挡不住「写别的专业」—— 专业负责人把 applyMajorId 填成别专业的，
     * 提报出来的单子归属就落在别人头上（且自己再也看不见）。
     *
     * @param applyMajorId 申请单上的发起专业
     * @return 不允许时返回中文原因，允许返回 null
     */
    private String submitError(Long applyMajorId) {
        Scope scope = currentScope();
        if (scope.unrestricted())return null;
        if (scope.byMajor())
            return scope.majorId().equals(applyMajorId) ? null : "无权代其他专业提报产业链申请";
        if (scope.byCollege())
            return inMyCollege(applyMajorId, scope.collegeId()) ? null : "无权代其他学院提报产业链申请";
        return "无权提报产业链申请";
    }

    /**
     * 某专业是否属于指定学院
     */
    private boolean inMyCollege(Long majorId, Long collegeId) {
        if (majorId == null || collegeId == null)return false;
        return collegeId.equals(orgNameMapper.selectCollegeIdByMajorId(majorId));
    }

    /**
     * 取学院下未删除的专业ID集合（申请单没有 college_id 直列，学院归属要绕 org_major）
     */
    private List<Long> majorIdsOfCollege(Long collegeId) {
        LambdaQueryWrapper<OrgMajor> lqw = new LambdaQueryWrapper<>();
        lqw.eq(OrgMajor::getCollegeId, collegeId);
        lqw.eq(OrgMajor::getDelFlag, DEL_FLAG_NORMAL);
        return majorMapper.selectList(lqw).stream().map(OrgMajor::getMajorId).collect(Collectors.toList());
    }

    /**
     * 申请单字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、行业存在、环节序列格式）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param chainApply 申请单
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateChainApply(DimChainApply chainApply) {
        if (chainApply == null)return "申请单不能为空";
        if (StringUtils.isEmpty(chainApply.getChainName()))return "申请链名不能为空";
        if (chainApply.getChainName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("链名长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        if (chainApply.getApplyMajorId() == null)return "发起专业不能为空";
        // 逻辑外键：发起专业必须存在
        OrgMajor major = majorMapper.selectById(chainApply.getApplyMajorId());
        if (major == null || !DEL_FLAG_NORMAL.equals(major.getDelFlag()))
            return StringUtils.format("发起专业不存在或已删除：{}", chainApply.getApplyMajorId());
        if (chainApply.getApplyUserId() == null)return "发起人不能为空";
        // 拟挂行业可选，但填了必须存在（已逻辑删除的视为不存在）
        if (chainApply.getGbId() != null
                && gbIndustryMapper.selectOne(new LambdaQueryWrapper<DimGbIndustry>()
                        .eq(DimGbIndustry::getGbId, chainApply.getGbId())
                        .eq(DimGbIndustry::getDelFlag, DEL_FLAG_NORMAL)
                        .last("limit 1")) == null)
            return StringUtils.format("拟挂行业不存在：{}", chainApply.getGbId());
        if (StringUtils.isNotEmpty(chainApply.getLinksJson())) {
            try {
                parseLinksJson(chainApply.getLinksJson());
            } catch (ServiceException e) {
                return e.getMessage();
            }
        }
        return null;
    }

    /**
     * 解析拟建环节序列 JSON：[{link_code,link_name,link_order,stage_level?}]
     *
     * 格式非法或缺少必填键时抛出业务异常。stage_level 可选（up上游/mid中游/down下游），
     * 写了就必须是字典 eval_chain_stage 里的值 —— 这条 JSON 是专业提报的原始文本，
     * 审批通过后会直接落进 dim_chain_link.stage_level 供岗位图分段，脏值必须在入口拦掉。
     *
     * @param linksJson 环节序列 JSON
     * @return 环节列表（顺序保持）
     */
    private List<Map<String, Object>> parseLinksJson(String linksJson) {
        List<Map<String, Object>> links;
        try
        {
            links = objectMapper.readValue(linksJson, new TypeReference<List<Map<String, Object>>>()
            {
            });
        }
        catch (Exception e)
        {
            throw new ServiceException("拟建环节序列格式非法，应为 [{link_code,link_name,link_order}] 数组");
        }
        List<Map<String, Object>> result = new ArrayList<>();
        for (Map<String, Object> link : links)
        {
            Object code = link.get("link_code");
            Object name = link.get("link_name");
            if (code == null || StringUtils.isEmpty(String.valueOf(code)) || name == null
                    || StringUtils.isEmpty(String.valueOf(name)))
            {
                throw new ServiceException("拟建环节序列中每条都必须包含 link_code 与 link_name");
            }
            Object stage = link.get("stage_level");
            if (stage != null && StringUtils.isNotEmpty(String.valueOf(stage))
                    && sztbDictMapper.existsDictValue(SztbDictTypes.CHAIN_STAGE, String.valueOf(stage)) == null)
            {
                throw new ServiceException(StringUtils.format("拟建环节序列的链段层级非法：{}", stage));
            }
            result.add(link);
        }
        return result;
    }

    /**
     * 生成下一个可用的链编码（IC-001 起，跳过已占用的）
     *
     * @return 可用编码
     */
    private String generateChainCode() {
        for (int i = 1; i <= CODE_GENERATE_MAX_TRY; i++)
        {
            String candidate = CODE_PREFIX + String.format("%03d", i);
            if (chainMapper.countByCode(candidate) == 0)
            {
                return candidate;
            }
        }
        throw new ServiceException("链编码已用尽，请联系管理员手工处理");
    }
}
