package com.ruoyi.sztb.org.service.impl;

import java.util.List;
import java.util.Map;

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
import com.ruoyi.sztb.org.domain.create.DimIndicatorCreate;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.domain.query.DimIndicatorQuery;
import com.ruoyi.sztb.org.domain.update.DimIndicatorUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndicatorVo;
import com.ruoyi.sztb.org.mapper.DimIndicatorMapper;
import com.ruoyi.sztb.org.mapping.DimIndicatorMapping;
import com.ruoyi.sztb.org.service.IDimIndicatorService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 指标字典服务实现
 *
 * 删除为逻辑删除（del_flag=2），删除前做引用守卫（导入行数据），
 * 删除动作写审计日志留痕。
 *
 * <p><b>归属页面（page_code）不由前端传</b>：它是图取数的过滤条件
 * （ImpRowDataServiceImpl 按 P07/P08 捞指标，招生图/就业图与专业列表的招生完成率都靠它），
 * 新增时按 indicator_code 的前缀兜底推导（enroll.* → P07 / employ.* → P08 …），推不出来才留空并告警。
 * 编辑时该字段视为「不修改」，避免前端不传或误传空串把已有归属写成空、指标从图上静默消失。
 *
 * <p>{@code component_code} 已随前端改版废弃：接口不收也不返回，库列与历史数据保留不动。
 *
 * @author ocy
 */
@Service
public class DimIndicatorServiceImpl implements IDimIndicatorService {

    private static final Logger log = LoggerFactory.getLogger(DimIndicatorServiceImpl.class);

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 已删除 */
    private static final String DEL_FLAG_DELETED = "2";

    /** 默认状态：正常 */
    private static final String STATUS_NORMAL = "0";

    /** 默认数据来源：导入 */
    private static final String DATA_SOURCE_IMPORT = "import";

    /** 默认趋势年数 */
    private static final int TREND_YEARS_DEFAULT = 1;

    /**
     * 指标编码前缀 → 归属页面（dict: eval_comp_code）
     *
     * 与库内现有指标的实际取值一一对应：8 个前缀 ↔ 8 个页面码，不存在一对多
     * （2026-10-05 直连库核对 `GROUP BY prefix, page_code HAVING COUNT(DISTINCT page_code) > 1` 为空）。
     * 字典 eval_comp_code 另有 P11b（专家库），当前无指标使用，故不在此列。
     */
    private static final Map<String, String> PAGE_CODE_BY_PREFIX = Map.of(
            "industry", "P05",
            "post", "P06",
            "enroll", "P07",
            "employ", "P08",
            "ability", "P09",
            "verdict", "P10",
            "review", "P11",
            "batch", "P11a");

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_INDICATOR = "dim_indicator";

    /** 指标名长度上限 */
    private static final int NAME_MAX_LENGTH = 100;

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 删除动作 */
    private static final String ACTION_DELETE = "删除";

    @Autowired
    private DimIndicatorMapper indicatorMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<DimIndicatorVo> pageQuery(DimIndicatorQuery query) {
        LambdaQueryWrapper<DimIndicator> lqw = new LambdaQueryWrapper<>();
        lqw.eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL);
        lqw.like(StringUtils.isNotEmpty(query.getIndicatorCode()), DimIndicator::getIndicatorCode,
                query.getIndicatorCode());
        lqw.like(StringUtils.isNotEmpty(query.getIndicatorName()), DimIndicator::getIndicatorName,
                query.getIndicatorName());
        lqw.eq(StringUtils.isNotEmpty(query.getDirection()), DimIndicator::getDirection, query.getDirection());
        lqw.eq(StringUtils.isNotEmpty(query.getDataSource()), DimIndicator::getDataSource, query.getDataSource());
        lqw.eq(StringUtils.isNotEmpty(query.getStatus()), DimIndicator::getStatus, query.getStatus());
        lqw.orderByDesc(DimIndicator::getIndicatorId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<DimIndicator> list = indicatorMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<DimIndicatorVo> dimIndicatorVos = DimIndicatorMapping.INSTANCE.to(list);
        TableDataInfo<DimIndicatorVo> table = new TableDataInfo<>(dimIndicatorVos , total);
        return table;
    }

    @Override
    public R<DimIndicatorVo> detail(Long indicatorId) {
        if (indicatorId == null)return R.fail("查询失败，指标ID不能为空");
        DimIndicator indicator = selectExisting(indicatorId);
        if (indicator == null)return R.fail("查询失败，没有此指标");
        return R.ok(DimIndicatorMapping.INSTANCE.to(indicator));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(DimIndicatorCreate create) {
        DimIndicator indicator = DimIndicatorMapping.INSTANCE.to(create);
        // 主键自增，不由前端传入
        indicator.setIndicatorId(null);
        indicator.setIndicatorCode(StringUtils.trim(indicator.getIndicatorCode()));
        // 归属页面：前端不传，按编码前缀兜底（enroll.* → P07 / employ.* → P08 …）；
        // 传了就以传的为准（仍走字典校验），前缀认不出来则留空并告警 —— 留空不报错，
        // 代价是该指标不会出现在任何图上（见类注释）。
        String pageCode = StringUtils.trim(indicator.getPageCode());
        indicator.setPageCode(StringUtils.isEmpty(pageCode) ? derivePageCode(indicator.getIndicatorCode()) : pageCode);
        if (StringUtils.isEmpty(indicator.getPageCode()))
            log.warn("指标编码前缀未识别出归属页面，page_code 留空，该指标不会进入任何图：indicatorCode={}",
                    indicator.getIndicatorCode());
        if (StringUtils.isEmpty(indicator.getDataSource()))indicator.setDataSource(DATA_SOURCE_IMPORT);
        if (indicator.getTrendYears() == null)indicator.setTrendYears(TREND_YEARS_DEFAULT);
        if (StringUtils.isEmpty(indicator.getStatus()))indicator.setStatus(STATUS_NORMAL);
        indicator.setDelFlag(DEL_FLAG_NORMAL);

        String invalid = validateIndicator(indicator);
        if (invalid != null)return R.fail("新增失败，" + invalid);
        // 指标编码全局唯一（uk_indicator_code）
        if (indicatorMapper.countByCode(indicator.getIndicatorCode()) > 0)
            return R.fail(StringUtils.format("新增失败，指标编码已存在：{}", indicator.getIndicatorCode()));

        boolean save = indicatorMapper.insert(indicator) > 0;
        if (!save)throw new ServiceException("新增指标失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.INDICATOR_ADD, BIZ_TYPE_INDICATOR,
                indicator.getIndicatorId(), indicator.getIndicatorCode(), null, indicator, false);
        log.info("指标已新增：indicatorId={}, indicatorCode={}", indicator.getIndicatorId(),
                indicator.getIndicatorCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateIndicator(DimIndicatorUpdate update) {
        DimIndicator existing = selectExisting(update.getIndicatorId());
        if (existing == null)return R.fail("编辑失败，没有此指标");
        // 指标编码不可修改（被导入数据与红线参数引用）
        if (StringUtils.isNotEmpty(update.getIndicatorCode())
                && !update.getIndicatorCode().equals(existing.getIndicatorCode()))
            return R.fail("编辑失败，指标编码不允许修改，如需变更请新建指标");

        DimIndicator indicator = DimIndicatorMapping.INSTANCE.to(update);
        // 部分更新：未传字段沿用原值
        indicator.setIndicatorCode(existing.getIndicatorCode());
        if (StringUtils.isEmpty(indicator.getIndicatorName()))indicator.setIndicatorName(existing.getIndicatorName());

        // 归属页面：**空值一律视为「不修改」**，回填原值。
        // 不靠 MyBatis-Plus 的 null 跳过是不够的：它只跳过 null，空串会被当成有效值写进 SET，
        // 把已有归属覆盖成空 —— 指标随即从招生图/就业图上消失，且没有任何报错。
        // 该字段现由编码前缀决定，前端已不再编辑，故「无法通过接口清空」是可接受的代价。
        String pageCode = StringUtils.trim(indicator.getPageCode());
        indicator.setPageCode(StringUtils.isEmpty(pageCode) ? existing.getPageCode() : pageCode);

        String invalid = validateIndicator(indicator);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        boolean edit = indicatorMapper.updateById(indicator) > 0;
        if (!edit)throw new ServiceException("编辑指标失败");

        DimIndicator updated = selectExisting(update.getIndicatorId());
        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.INDICATOR_EDIT, BIZ_TYPE_INDICATOR,
                indicator.getIndicatorId(), existing.getIndicatorCode(), existing, updated, false);
        log.info("指标已编辑：indicatorId={}, indicatorCode={}", indicator.getIndicatorId(),
                indicator.getIndicatorCode());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> deleteIndicator(Long indicatorId) {
        DimIndicator existing = selectExisting(indicatorId);
        if (existing == null)return R.fail("删除失败，没有此指标");

        // 防孤儿：指标被导入行数据引用时不允许删除
        long rowCount = indicatorMapper.countImpRowRef(existing.getIndicatorCode());
        if (rowCount > 0)
            return R.fail(StringUtils.format("删除失败，该指标被 {} 条导入行数据引用，不允许删除", rowCount));

        DimIndicator indicator = new DimIndicator();
        indicator.setIndicatorId(indicatorId);
        indicator.setDelFlag(DEL_FLAG_DELETED);
        boolean remove = indicatorMapper.updateById(indicator) > 0;
        if (!remove)throw new ServiceException("删除指标失败");

        bizAuditService.recordChange(SztbAuditModule.ORG, SztbAuditAction.INDICATOR_DELETE, BIZ_TYPE_INDICATOR,
                indicatorId, existing.getIndicatorCode(), existing, null, false);
        log.info("指标已逻辑删除：indicatorId={}, indicatorCode={}", indicatorId, existing.getIndicatorCode());
        return R.to(remove, null, ACTION_DELETE);
    }

    /**
     * 按ID查询未删除的指标
     *
     * @param indicatorId 指标ID
     * @return 指标，不存在或已删除返回 null
     */
    private DimIndicator selectExisting(Long indicatorId) {
        if (indicatorId == null)return null;
        return indicatorMapper.selectOne(new LambdaQueryWrapper<DimIndicator>()
                .eq(DimIndicator::getIndicatorId, indicatorId)
                .eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL)
                .last("limit 1"));
    }

    /**
     * 指标字段校验
     *
     * 只做与库内数据相关的校验（字典命中）；
     * 必填项与长度由 Create/Update 上的 jakarta 校验注解前置拦截。
     *
     * @param indicator 指标
     * @return 校验不通过的原因，通过返回 null
     */
    private String validateIndicator(DimIndicator indicator) {
        if (StringUtils.isEmpty(indicator.getIndicatorCode()))return "指标编码不能为空";
        if (StringUtils.isEmpty(indicator.getIndicatorName()))return "指标名称不能为空";
        if (indicator.getIndicatorName().length() > NAME_MAX_LENGTH)
            return StringUtils.format("指标名称长度不能超过 {} 个字符", NAME_MAX_LENGTH);
        // pageCode 可能来自编码前缀推导，也要过字典；component_code 已废弃，不再校验
        if (StringUtils.isNotEmpty(indicator.getPageCode())
                && sztbDictMapper.existsDictValue(SztbDictTypes.COMP_CODE, indicator.getPageCode()) == null)
            return StringUtils.format("所属页面非法：{}", indicator.getPageCode());
        if (StringUtils.isNotEmpty(indicator.getDirection())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DIRECTION, indicator.getDirection()) == null)
            return StringUtils.format("指标方向非法：{}", indicator.getDirection());
        if (StringUtils.isNotEmpty(indicator.getDataSource())
                && sztbDictMapper.existsDictValue(SztbDictTypes.DATA_SOURCE, indicator.getDataSource()) == null)
            return StringUtils.format("数据来源非法：{}", indicator.getDataSource());
        return null;
    }

    /**
     * 按指标编码前缀推导归属页面
     *
     * 指标编码的约定是 {@code 域.指标名}（enroll.completeRate / employ.matchRate），
     * 域名即归属图，故取第一个点号之前的部分查表。**精确匹配、不做大小写归一**——
     * 编码本身是全小写约定，悄悄接受 Enroll.* 只会让写错的编码在库里留下一堆异构值。
     *
     * @param indicatorCode 指标编码
     * @return 页面码（dict: eval_comp_code）；无点号或前缀不在表内返回 null
     */
    private String derivePageCode(String indicatorCode) {
        if (StringUtils.isEmpty(indicatorCode))return null;
        int dot = indicatorCode.indexOf('.');
        if (dot <= 0)return null;
        return PAGE_CODE_BY_PREFIX.get(indicatorCode.substring(0, dot));
    }
}
