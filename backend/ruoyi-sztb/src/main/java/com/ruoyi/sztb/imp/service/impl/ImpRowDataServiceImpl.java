package com.ruoyi.sztb.imp.service.impl;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.domain.entity.ImpRowData;
import com.ruoyi.sztb.imp.domain.query.ImpRowDataQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpRowDataVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendPointVo;
import com.ruoyi.sztb.imp.domain.vo.ImpTrendVo;
import com.ruoyi.sztb.imp.mapper.ImpRowDataMapper;
import com.ruoyi.sztb.imp.mapping.ImpRowDataMapping;
import com.ruoyi.sztb.imp.service.IImpRowDataService;
import com.ruoyi.sztb.org.domain.entity.DimIndicator;
import com.ruoyi.sztb.org.mapper.DimIndicatorMapper;
import com.ruoyi.sztb.support.service.IEvalParamService;

/**
 * 导入指标明细服务实现（模块 03 / T03-3）
 *
 * 只读。行数据由导入引擎产生 —— 要改数据只能驳回批次后重传，
 * 这与 imp_row_data 没有 del_flag、带 source_row_no 可回溯源文件行号的设计一致。
 *
 * <p><b>行级收窄（2026-09-29 补）：</b>拿到 {@code sztb:impRow:list} 的是教务处 /
 * 校领导，两者在 {@code sys_user_ext} 都无绑定、都不受限 —— 收窄分支当前无人命中
 * （原命中的 108 院长角色已于 2026-09-27 废除）。口径见 {@link ImpPermissionSupport}。
 *
 * <p><b>只出已入库批次的行（2026-09-29 补）：</b>见 {@link #pageQuery} 里的说明 ——
 * 在途与被驳回批次的行也躺在 {@code imp_row_data} 里，本接口原先会把它们一起返回。
 *
 * @author ocy
 */
@Service
public class ImpRowDataServiceImpl implements IImpRowDataService {

    /** 未删除 */
    private static final String DEL_FLAG_NORMAL = "0";

    /** 指标/字典状态：正常启用 */
    private static final String STATUS_NORMAL = "0";

    @Autowired
    private ImpRowDataMapper rowDataMapper;

    @Autowired
    private ImpPermissionSupport permissionSupport;

    @Autowired
    private DimIndicatorMapper dimIndicatorMapper;

    @Autowired
    private IEvalParamService evalParamService;

    @Override
    public TableDataInfo<ImpRowDataVo> pageQuery(ImpRowDataQuery query) {
        ImpRowDataQuery condition = query == null ? new ImpRowDataQuery() : query;
        LambdaQueryWrapper<ImpRowData> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getImportId() != null, ImpRowData::getImportId, condition.getImportId());
        lqw.eq(condition.getMajorId() != null, ImpRowData::getMajorId, condition.getMajorId());
        lqw.eq(condition.getIndicatorId() != null, ImpRowData::getIndicatorId, condition.getIndicatorId());
        lqw.eq(StringUtils.isNotEmpty(condition.getIndicatorCode()), ImpRowData::getIndicatorCode,
                condition.getIndicatorCode());
        lqw.eq(condition.getDataYear() != null, ImpRowData::getDataYear, condition.getDataYear());
        lqw.eq(StringUtils.isNotEmpty(condition.getDimKey()), ImpRowData::getDimKey, condition.getDimKey());
        lqw.eq(StringUtils.isNotEmpty(condition.getQualityTag()), ImpRowData::getQualityTag,
                condition.getQualityTag());
        lqw.eq(StringUtils.isNotEmpty(condition.getRowStatus()), ImpRowData::getRowStatus,
                condition.getRowStatus());
        // 行级收窄：必须在排序之前。不传 majorId 时原先能查全校各专业的行数据
        permissionSupport.applyRowDataScope(lqw);
        // 只出**已入库**（stored）批次的行（2026-09-29 补）。imp_row_data 里不止 stored 的行：
        // 通过行是在 upload 阶段就写进去的（那时批次还是 diff_confirm），
        // 而 reject 只改批次状态、**不删行** —— 被驳回批次的行会一直留在表里。
        // 本接口是 P07 招生图 / P08 就业图的数据源，把未定格的数据、尤其是
        // 被判定「不可用」的数据喂给图，等于让图说谎。
        // 口径与 BR-DQ-02 的 selectStoredKeys（「既有数据」= stored）保持一致。
        // 前端「导入指标明细」页是纯只读台账，差异确认走的是 errorRow/list + diff_json，
        // 不靠本接口做「确认前预览」，故按 stored 收口不会挡掉正常流程。
        lqw.inSql(ImpRowData::getImportId,
                "select import_id from imp_batch where status = 'stored'");
        // 趋势图的取数顺序：同专业同时按年份排，指标内按维度排
        lqw.orderByAsc(ImpRowData::getMajorId);
        lqw.orderByAsc(ImpRowData::getIndicatorCode);
        lqw.orderByAsc(ImpRowData::getDataYear);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<ImpRowData> list = rowDataMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<ImpRowDataVo> impRowDataVos = ImpRowDataMapping.INSTANCE.to(list);
        // 2026-11-01：「导入指标明细」页的指标列改显示中文名，这里按本页出现的
        // indicator_id 一次查回名字填进去（本页最多 50 行、指标字典 30 余条）。
        // 不改成 Mapper XML 里 join dim_indicator：本表是趋势图的数据源，
        // 列表查询的列与口径不要为展示字段动。
        fillIndicatorNames(impRowDataVos);
        TableDataInfo<ImpRowDataVo> table = new TableDataInfo<>(impRowDataVos, total);
        return table;
    }

    /**
     * 回填指标中文名
     *
     * <p>指标被删除（历史行可能挂着已删的编码，如 8025）时取不到名字，
     * 保持 null，由前端回退显示编码 —— 不显示空白更不容易被误读成「数据缺失」。
     *
     * @param rows 本页行（就地修改）
     */
    private void fillIndicatorNames(List<ImpRowDataVo> rows)
    {
        if (rows == null || rows.isEmpty()) return;
        List<Long> indicatorIds = rows.stream().map(ImpRowDataVo::getIndicatorId).filter(Objects::nonNull)
                .distinct().collect(Collectors.toList());
        if (indicatorIds.isEmpty()) return;
        Map<Long, String> nameById = new HashMap<>();
        for (DimIndicator indicator : dimIndicatorMapper.selectBatchIds(indicatorIds))
            nameById.put(indicator.getIndicatorId(), indicator.getIndicatorName());
        for (ImpRowDataVo row : rows)
            row.setIndicatorName(nameById.get(row.getIndicatorId()));
    }

    @Override
    public List<ImpTrendVo> trendSeries(Long majorId, String pageCode, Integer endYear) {
        if (majorId == null || StringUtils.isEmpty(pageCode))return new ArrayList<>();
        return trendSeriesBatch(Collections.singletonList(majorId), pageCode, endYear)
                .getOrDefault(majorId, new ArrayList<>());
    }

    @Override
    public Map<Long, List<ImpTrendVo>> trendSeriesBatch(Collection<Long> majorIds, String pageCode, Integer endYear) {
        if (majorIds == null || majorIds.isEmpty() || StringUtils.isEmpty(pageCode))return new HashMap<>();

        // 1. 该页面下启用中的指标，一次查回（口径与指标种子一致：未删且启用）。
        //    按 indicator_id 升序，图的项序稳定，不会因编码字母序变动而跳来跳去。
        List<DimIndicator> indicators = dimIndicatorMapper.selectList(new LambdaQueryWrapper<DimIndicator>()
                .eq(DimIndicator::getPageCode, pageCode)
                .eq(DimIndicator::getDelFlag, DEL_FLAG_NORMAL)
                .eq(DimIndicator::getStatus, STATUS_NORMAL)
                .orderByAsc(DimIndicator::getIndicatorId));
        if (indicators.isEmpty())return new HashMap<>();

        // 2. 一次性取回这些专业在这些指标上的全部已入库行，内存里按专业分组 ——
        //    与 pageQuery 同一口径的「只取 stored 批次」条件；200 个专业也只有一次 IN 查询。
        List<String> codes = indicators.stream().map(DimIndicator::getIndicatorCode).collect(Collectors.toList());
        LambdaQueryWrapper<ImpRowData> lqw = new LambdaQueryWrapper<>();
        lqw.in(ImpRowData::getMajorId, majorIds);
        lqw.in(ImpRowData::getIndicatorCode, codes);
        lqw.inSql(ImpRowData::getImportId,
                "select import_id from imp_batch where status = 'stored'");
        lqw.orderByAsc(ImpRowData::getMajorId);
        lqw.orderByAsc(ImpRowData::getIndicatorCode);
        lqw.orderByAsc(ImpRowData::getDataYear);
        List<ImpRowData> rows = rowDataMapper.selectList(lqw);

        Map<Long, List<ImpRowData>> byMajor = rows.stream()
                .collect(Collectors.groupingBy(ImpRowData::getMajorId));

        // 3. 逐专业构造；无数据的专业也保留键、映射为空列表（调用方不用判 null）
        Map<Long, List<ImpTrendVo>> result = new HashMap<>();
        for (Long majorId : majorIds) {
            result.put(majorId, buildSeries(indicators, byMajor.getOrDefault(majorId, Collections.emptyList()), endYear));
        }
        return result;
    }

    /**
     * 按指标构造趋势序列（单专业）—— {@link #trendSeries} 与 {@link #trendSeriesBatch} 共用的口径单点
     *
     * <p>窗口口径：anchor 取该专业全部行（不限指标）的最大年份 —— 不用自然年，
     * 今年还没导入时按自然年取会让整张图空白，看起来像「专业没数据」，实际是「数据还没来」；
     * 每个指标只保留自己 {@code trendYears} 窗口内的年份，窗口外不返回。
     *
     * @param indicators 页面下启用中的指标（已按 indicator_id 升序）
     * @param majorRows  该专业在这些指标上的已入库行（已按指标/年份升序）
     * @param endYear    调用方指定的窗口末年；null = 按数据自身最大年份自动定
     * @return 指标趋势序列，按指标ID升序
     */
    private List<ImpTrendVo> buildSeries(List<DimIndicator> indicators, List<ImpRowData> majorRows, Integer endYear) {
        Integer anchor = endYear;
        if (anchor == null) {
            anchor = majorRows.stream().map(ImpRowData::getDataYear).filter(Objects::nonNull)
                    .max(Integer::compareTo).orElse(null);
        }

        Map<String, List<ImpRowData>> byCode = majorRows.stream()
                .collect(Collectors.groupingBy(ImpRowData::getIndicatorCode));

        List<ImpTrendVo> result = new ArrayList<>();
        for (DimIndicator indicator : indicators) {
            ImpTrendVo vo = new ImpTrendVo();
            vo.setIndicatorCode(indicator.getIndicatorCode());
            vo.setIndicatorName(indicator.getIndicatorName());
            vo.setUnit(indicator.getUnit());
            vo.setDirection(indicator.getDirection());
            vo.setTrendYears(indicator.getTrendYears());
            vo.setCaliber(indicator.getCaliber());
            vo.setRefParamKey(indicator.getRefParamKey());
            // 阈值（如政策红线）现取参数表，不硬编码；取不到就留 null，由前端决定是否画警戒线
            if (StringUtils.isNotEmpty(indicator.getRefParamKey())) {
                vo.setRefParamValue(evalParamService.getValue(indicator.getRefParamKey()));
            }

            int years = (indicator.getTrendYears() == null || indicator.getTrendYears() < 1)
                    ? 1 : indicator.getTrendYears();
            Integer windowStart = anchor == null ? null : anchor - years + 1;

            List<ImpTrendPointVo> points = new ArrayList<>();
            for (ImpRowData row : byCode.getOrDefault(indicator.getIndicatorCode(), Collections.emptyList())) {
                // anchor 为空 = 该专业在此页面上一条数据都没有，points 留空；
                // 否则只保留窗口内的年份
                if (windowStart != null && (row.getDataYear() == null
                        || row.getDataYear() < windowStart || row.getDataYear() > anchor)) {
                    continue;
                }
                points.add(new ImpTrendPointVo(row.getDataYear(), row.getValueNum(), row.getValueText(),
                        row.getCompareValue(), row.getCompareYear(), row.getDimKey(), row.getQualityTag()));
            }
            vo.setPoints(points);
            result.add(vo);
        }
        return result;
    }
}
