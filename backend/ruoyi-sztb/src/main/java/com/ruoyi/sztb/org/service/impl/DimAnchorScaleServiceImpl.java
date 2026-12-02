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
import com.ruoyi.sztb.org.domain.create.DimAnchorScaleCreate;
import com.ruoyi.sztb.org.domain.entity.DimAnchorScale;
import com.ruoyi.sztb.org.domain.query.DimAnchorScaleQuery;
import com.ruoyi.sztb.org.domain.update.DimAnchorScaleUpdate;
import com.ruoyi.sztb.org.domain.vo.DimAnchorScaleVo;
import com.ruoyi.sztb.org.mapper.DimAnchorScaleMapper;
import com.ruoyi.sztb.org.mapping.DimAnchorScaleMapping;
import com.ruoyi.sztb.org.service.IDimAnchorScaleService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 锚点评级量表服务实现
 *
 * T01-7 / BR-DICT-05 版本化约定：历史评分引旧版本，条目内容不可修改——
 * 新增档位 = 新版本行；本服务不提供内容更新与删除，仅可变更 status 停用。
 *
 * @author ocy
 */
@Service
public class DimAnchorScaleServiceImpl implements IDimAnchorScaleService {

    private static final Logger log = LoggerFactory.getLogger(DimAnchorScaleServiceImpl.class);

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_SCALE = "dim_anchor_scale";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    @Autowired
    private DimAnchorScaleMapper anchorScaleMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimAnchorScaleVo> pageQuery(DimAnchorScaleQuery query) {
        LambdaQueryWrapper<DimAnchorScale> lqw = new LambdaQueryWrapper<>();
        lqw.eq(query.getScaleVersion() != null, DimAnchorScale::getScaleVersion, query.getScaleVersion());
        lqw.eq(query.getDimCode() != null, DimAnchorScale::getDimCode, query.getDimCode());
        lqw.eq(query.getAnchorLevel() != null, DimAnchorScale::getAnchorLevel, query.getAnchorLevel());
        lqw.eq(query.getStatus() != null, DimAnchorScale::getStatus, query.getStatus());
        lqw.orderByDesc(DimAnchorScale::getScaleVersion);
        lqw.orderByAsc(DimAnchorScale::getDimCode);
        lqw.orderByAsc(DimAnchorScale::getAnchorLevel);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimAnchorScale> list = anchorScaleMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimAnchorScaleVo> dimAnchorScaleVos = DimAnchorScaleMapping.INSTANCE.to(list);
        TableDataInfo<DimAnchorScaleVo> table = new TableDataInfo<>(dimAnchorScaleVos, total);
        return table;
    }

    @Override
    public R<DimAnchorScaleVo> detail(Long scaleId) {
        if (scaleId == null)return R.fail("查询失败，量表条目ID不能为空");
        DimAnchorScale anchorScale = anchorScaleMapper.selectById(scaleId);
        if (anchorScale == null)return R.fail("查询失败，没有此量表条目");
        return R.ok(DimAnchorScaleMapping.INSTANCE.to(anchorScale));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimAnchorScaleCreate create) {
        // 维度必须命中字典 eval_ability_dim
        if (sztbDictMapper.existsDictValue(SztbDictTypes.ABILITY_DIM, create.getDimCode()) == null)
            return R.fail("新增失败，维度非法：" + create.getDimCode());
        // 「版本 + 维度 + 档位」三元组唯一（uk_scale_ver_dim_level）
        if (anchorScaleMapper.countByVerDimLevel(create.getScaleVersion(), create.getDimCode(),
                create.getAnchorLevel()) > 0)
            return R.fail(StringUtils.format("新增失败，该版本下该维度该档位已存在条目：{}/{}/{}",
                    create.getScaleVersion(), create.getDimCode(), create.getAnchorLevel()));

        DimAnchorScale anchorScale = DimAnchorScaleMapping.INSTANCE.to(create);
        anchorScale.setScaleId(null);
        if (anchorScale.getStatus() == null)anchorScale.setStatus(STATUS_NORMAL);

        boolean save = anchorScaleMapper.insert(anchorScale) > 0;
        if (!save)throw new ServiceException("新增量表条目失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ANCHOR_SCALE_ADD, BIZ_TYPE_SCALE,
                anchorScale.getScaleId(), bizKey(anchorScale), null, anchorScale, false);
        log.info("量表条目已新增：scaleId={}, version={}, dim={}, level={}", anchorScale.getScaleId(),
                anchorScale.getScaleVersion(), anchorScale.getDimCode(), anchorScale.getAnchorLevel());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateAnchorScale(DimAnchorScaleUpdate update) {
        DimAnchorScale existing = anchorScaleMapper.selectById(update.getScaleId());
        if (existing == null)return R.fail("编辑失败，没有此量表条目");

        // 版本化数据（T01-7）：只允许改 status，其余内容字段一律不动
        DimAnchorScale anchorScale = new DimAnchorScale();
        anchorScale.setScaleId(update.getScaleId());
        anchorScale.setStatus(update.getStatus());

        boolean edit = anchorScaleMapper.updateById(anchorScale) > 0;
        if (!edit)throw new ServiceException("编辑量表条目状态失败");

        DimAnchorScale updated = anchorScaleMapper.selectById(update.getScaleId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.ANCHOR_SCALE_EDIT, BIZ_TYPE_SCALE,
                update.getScaleId(), bizKey(existing), existing, updated, false);
        log.info("量表条目状态已变更：scaleId={}, status={}", update.getScaleId(), update.getStatus());
        return R.to(edit, null, ACTION_EDIT);
    }

    /**
     * 审计日志里的业务标识：版本/维度/档位
     *
     * @param anchorScale 量表条目
     * @return 业务标识
     */
    private String bizKey(DimAnchorScale anchorScale) {
        return StringUtils.format("{}/{}/{}", anchorScale.getScaleVersion(), anchorScale.getDimCode(),
                anchorScale.getAnchorLevel());
    }
}
