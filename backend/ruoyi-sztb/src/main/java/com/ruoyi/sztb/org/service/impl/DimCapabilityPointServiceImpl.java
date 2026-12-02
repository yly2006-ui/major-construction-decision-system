package com.ruoyi.sztb.org.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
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
import com.ruoyi.sztb.org.domain.create.DimCapabilityPointCreate;
import com.ruoyi.sztb.org.domain.entity.DimCapabilityPoint;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import com.ruoyi.sztb.org.domain.query.DimCapabilityPointQuery;
import com.ruoyi.sztb.org.domain.update.DimCapabilityPointUpdate;
import com.ruoyi.sztb.org.domain.vo.DimCapabilityPointVo;
import com.ruoyi.sztb.org.mapper.DimCapabilityPointMapper;
import com.ruoyi.sztb.org.mapper.OrgMajorMapper;
import com.ruoyi.sztb.org.mapping.DimCapabilityPointMapping;
import com.ruoyi.sztb.org.service.IDimCapabilityPointService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 能力点主数据服务实现
 *
 * 三维映射（岗位→能力点→课程）的中间级，1.0 由专业负责人在填报时自主新增（T01-6）。
 *
 * @author ocy
 */
@Service
public class DimCapabilityPointServiceImpl implements IDimCapabilityPointService {

    private static final Logger log = LoggerFactory.getLogger(DimCapabilityPointServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 暂未归属专业（major_id=0） */
    private static final long MAJOR_ID_UNASSIGNED = 0L;

    /** 默认来源：人工填报（专业自主新增） */
    private static final String SOURCE_MANUAL = "manual";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_CAP = "dim_capability_point";

    /** 能力点名长度上限 */
    private static final int NAME_MAX_LENGTH = 150;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimCapabilityPointMapper capPointMapper;

    @Autowired
    private OrgMajorMapper majorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimCapabilityPointVo> pageQuery(DimCapabilityPointQuery query) {
        LambdaQueryWrapper<DimCapabilityPoint> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimCapabilityPoint::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getCapCode()), DimCapabilityPoint::getCapCode, query.getCapCode());
        lqw.like(StringUtils.isNotEmpty(query.getCapName()), DimCapabilityPoint::getCapName, query.getCapName());
        lqw.eq(query.getMajorId() != null, DimCapabilityPoint::getMajorId, query.getMajorId());
        lqw.eq(StringUtils.isNotEmpty(query.getCapType()), DimCapabilityPoint::getCapType, query.getCapType());
        lqw.eq(StringUtils.isNotEmpty(query.getStatus()), DimCapabilityPoint::getStatus, query.getStatus());
        lqw.orderByDesc(DimCapabilityPoint::getCapId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimCapabilityPoint> list = capPointMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimCapabilityPointVo> dimCapabilityPointVos = DimCapabilityPointMapping.INSTANCE.to(list);
        TableDataInfo<DimCapabilityPointVo> table = new TableDataInfo<>(dimCapabilityPointVos , total);
        return table;
    }

    @Override
    public R<DimCapabilityPointVo> detail(Long capId) {
        if (capId == null)return R.fail("查询失败，能力点ID不能为空");
        DimCapabilityPoint capPoint = selectExisting(capId);
        if (capPoint == null)return R.fail("查询失败，没有此能力点");
        return R.ok(DimCapabilityPointMapping.INSTANCE.to(capPoint));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimCapabilityPointCreate create) {
        DimCapabilityPoint capPoint = DimCapabilityPointMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        capPoint.setCapId(null);

        String invalid = validateCapPoint(capPoint);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        if (capPoint.getMajorId() == null)capPoint.setMajorId(MAJOR_ID_UNASSIGNED);
        // 「专业 + 能力点名」联合唯一（uk_cap_major_name）
        if (capPointMapper.countByMajorName(capPoint.getMajorId(), StringUtils.trim(capPoint.getCapName())) > 0)
            return R.fail(StringUtils.format("新增失败，该专业下已存在同名能力点：{}", capPoint.getCapName()));

        if (StringUtils.isEmpty(capPoint.getSourceType()))capPoint.setSourceType(SOURCE_MANUAL);
        if (StringUtils.isEmpty(capPoint.getStatus()))capPoint.setStatus(STATUS_NORMAL);
        capPoint.setDelFlag(DEL_FLAG_NORMAL);

        boolean save = capPointMapper.insert(capPoint) > 0;
        if (!save)throw new ServiceException("新增能力点失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CAP_POINT_ADD, BIZ_TYPE_CAP,
                capPoint.getCapId(), capPoint.getCapName(), null, capPoint, false);
        log.info("能力点已新增：capId={}, capName={}", capPoint.getCapId(), capPoint.getCapName());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateCapPoint(DimCapabilityPointUpdate update) {
        DimCapabilityPoint existing = selectExisting(update.getCapId());
        if (existing == null)return R.fail("编辑失败，没有此能力点");

        DimCapabilityPoint capPoint = DimCapabilityPointMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值，delFlag 不通过本接口改动（字段不在 Update 中，天然为 null）
        if (StringUtils.isEmpty(capPoint.getCapName()))capPoint.setCapName(existing.getCapName());
        if (capPoint.getMajorId() == null)capPoint.setMajorId(existing.getMajorId());

        String invalid = validateCapPoint(capPoint);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        // 名称或专业变更时查重（uk_cap_major_name）
        boolean changed = !capPoint.getCapName().equals(existing.getCapName())
                || !capPoint.getMajorId().equals(existing.getMajorId());
        if (changed
                && capPointMapper.countByMajorName(capPoint.getMajorId(), StringUtils.trim(capPoint.getCapName())) > 0)
            return R.fail(StringUtils.format("编辑失败，该专业下已存在同名能力点：{}", capPoint.getCapName()));

        boolean edit = capPointMapper.updateById(capPoint) > 0;
        if (!edit)throw new ServiceException("编辑能力点失败");

        DimCapabilityPoint updated = selectExisting(update.getCapId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CAP_POINT_EDIT, BIZ_TYPE_CAP,
                capPoint.getCapId(), existing.getCapName(), existing, updated, false);
        log.info("能力点已编辑：capId={}, capName={}", capPoint.getCapId(), capPoint.getCapName());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteCapPoint(Long capId) {
        DimCapabilityPoint existing = selectExisting(capId);
        if (existing == null)return R.fail("删除失败，没有此能力点");

        // 防孤儿：能力点被三维映射引用时不允许删除
        long mapCount = capPointMapper.countCapMapRef(capId);
        if (mapCount > 0)
            return R.fail(StringUtils.format("删除失败，该能力点被 {} 条三维映射引用，不允许删除", mapCount));

        DimCapabilityPoint capPoint = new DimCapabilityPoint();
        capPoint.setCapId(capId);
        capPoint.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = capPointMapper.updateById(capPoint) > 0;
        if (!remove)throw new ServiceException("删除能力点失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.CAP_POINT_DELETE, BIZ_TYPE_CAP,
                capId, existing.getCapName(), existing, null, false);
        log.info("能力点已逻辑删除：capId={}, capName={}", capId, existing.getCapName());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的能力点
     *
     * @param capId 能力点ID
     * @return 能力点，不存在或已删除返回 null
     */
    private DimCapabilityPoint selectExisting(Long capId) {
        if (capId == null)return null;
        return capPointMapper.selectOne(new LambdaQueryWrapper<DimCapabilityPoint>()
                .eq(DimCapabilityPoint::getCapId, capId)
                .eq(DimCapabilityPoint::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 能力点字段校验
     *
     * 只做与库内数据相关的校验（逻辑外键、字典）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param capPoint 能力点
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateCapPoint(DimCapabilityPoint capPoint) {
        if (capPoint == null)return "能力点不能为空";
        if (StringUtils.isEmpty(capPoint.getCapName()))return "能力点名称不能为空";
        if (capPoint.getCapName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("能力点名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        // 逻辑外键：专业可选，填了必须存在（0=暂未归属）
        if (capPoint.getMajorId() != null && capPoint.getMajorId() != MAJOR_ID_UNASSIGNED) {
            OrgMajor major = majorMapper.selectById(capPoint.getMajorId());
            if (major == null || !DEL_FLAG_NORMAL.equals(major.getDelFlag()))
                return StringUtils.format("归属专业不存在或已删除：{}", capPoint.getMajorId());
        }
        if (StringUtils.isNotEmpty(capPoint.getCapType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.CAP_TYPE, capPoint.getCapType()) == null)
            return StringUtils.format("能力类型非法：{}", capPoint.getCapType());
        if (StringUtils.isNotEmpty(capPoint.getSourceType())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DATA_SOURCE, capPoint.getSourceType()) == null)
            return StringUtils.format("来源非法：{}", capPoint.getSourceType());
        return null;
    }
}
