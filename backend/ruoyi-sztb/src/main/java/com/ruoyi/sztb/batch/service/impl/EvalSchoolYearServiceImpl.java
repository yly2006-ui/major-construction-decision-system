package com.ruoyi.sztb.batch.service.impl;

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
import com.ruoyi.sztb.batch.domain.create.EvalSchoolYearCreate;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import com.ruoyi.sztb.batch.domain.query.EvalSchoolYearQuery;
import com.ruoyi.sztb.batch.domain.update.EvalSchoolYearUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearOptionVo;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearVo;
import com.ruoyi.sztb.batch.mapper.EvalSchoolYearMapper;
import com.ruoyi.sztb.batch.mapping.EvalSchoolYearMapping;
import com.ruoyi.sztb.batch.service.IEvalSchoolYearService;
import com.ruoyi.sztb.support.constant.SztbAuditAction;
import com.ruoyi.sztb.support.constant.SztbAuditModule;
import com.ruoyi.sztb.support.constant.SztbDictTypes;
import com.ruoyi.sztb.support.mapper.SztbDictMapper;
import com.ruoyi.sztb.support.service.IBizAuditService;

/**
 * 学年服务实现（模块 02，T02-1、BR-ACAD-01）
 *
 * 主时钟唯一性说明：eval_school_year.is_current 在库里只有普通索引 idx_year_current，
 * **没有唯一约束**，所以「全局唯一一个为 1」必须由 setCurrent 在同一事务内
 * 「先清零、再置一」来保证；本类不提供直接改 is_current 的入口。
 *
 * @author ocy
 */
@Service
public class EvalSchoolYearServiceImpl implements IEvalSchoolYearService {

    private static final Logger log = LoggerFactory.getLogger(EvalSchoolYearServiceImpl.class);

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    /** 是否标记：否 */
    private static final String FLAG_NO = "0";

    /** 默认学年状态：规划 */
    private static final String YEAR_STATUS_PLAN = "plan";

    /** 已归档学年状态：不可再设为当前学年 */
    private static final String YEAR_STATUS_CLOSED = "closed";

    /** 审计里的业务对象类型 */
    private static final String BIZ_TYPE_YEAR = "eval_school_year";

    /** 新增动作 */
    private static final String ACTION_ADD = "新增";

    /** 编辑动作 */
    private static final String ACTION_EDIT = "编辑";

    /** 切换动作 */
    private static final String ACTION_SET_CURRENT = "切换当前学年";

    @Autowired
    private EvalSchoolYearMapper schoolYearMapper;

    @Autowired
    private SztbDictMapper sztbDictMapper;

    @Autowired
    private IBizAuditService bizAuditService;

    @Override
    public TableDataInfo<EvalSchoolYearVo> pageQuery(EvalSchoolYearQuery query) {
        EvalSchoolYearQuery condition = query == null ? new EvalSchoolYearQuery() : query;
        LambdaQueryWrapper<EvalSchoolYear> lqw = new LambdaQueryWrapper<>();
        lqw.like(StringUtils.isNotEmpty(condition.getYearCode()), EvalSchoolYear::getYearCode, condition.getYearCode());
        lqw.like(StringUtils.isNotEmpty(condition.getYearName()), EvalSchoolYear::getYearName, condition.getYearName());
        lqw.eq(StringUtils.isNotEmpty(condition.getYearStatus()), EvalSchoolYear::getYearStatus, condition.getYearStatus());
        lqw.eq(StringUtils.isNotEmpty(condition.getIsCurrent()), EvalSchoolYear::getIsCurrent, condition.getIsCurrent());
        // 当前学年排最前，其余按学年号倒序（新的在前）
        lqw.orderByDesc(EvalSchoolYear::getIsCurrent);
        lqw.orderByDesc(EvalSchoolYear::getYearCode);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<EvalSchoolYear> list = schoolYearMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<EvalSchoolYearVo> evalSchoolYearVos = EvalSchoolYearMapping.INSTANCE.to(list);
        TableDataInfo<EvalSchoolYearVo> table = new TableDataInfo<>(evalSchoolYearVos, total);
        return table;
    }

    @Override
    public R<EvalSchoolYearVo> detail(Long yearId) {
        if (yearId == null)return R.fail("查询失败，学年ID不能为空");
        EvalSchoolYear schoolYear = schoolYearMapper.selectById(yearId);
        if (schoolYear == null)return R.fail("查询失败，没有此学年");
        return R.ok(EvalSchoolYearMapping.INSTANCE.to(schoolYear));
    }

    @Override
    public List<EvalSchoolYearOptionVo> optionList() {
        LambdaQueryWrapper<EvalSchoolYear> lqw = new LambdaQueryWrapper<>();
        // 下拉按学年号升序：从上到下由小到大（2024-2025 → 2025-2026 → 2026-2027）。
        // year_code 是定长 YYYY-YYYY，字典序即时间序，无需按 start_date 排。
        lqw.orderByAsc(EvalSchoolYear::getYearCode);
        // 不 startPage：学年总量极小，全量下发，分页会切散顺序
        return EvalSchoolYearMapping.INSTANCE.toOptions(schoolYearMapper.selectList(lqw));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> create(EvalSchoolYearCreate create) {
        EvalSchoolYear schoolYear = EvalSchoolYearMapping.INSTANCE.to(create);
        schoolYear.setYearId(null);
        schoolYear.setYearCode(StringUtils.trim(schoolYear.getYearCode()));
        schoolYear.setYearName(StringUtils.trim(schoolYear.getYearName()));
        // 新增的学年一律不是当前学年，切换走 setCurrent（BR-ACAD-01）
        schoolYear.setIsCurrent(FLAG_NO);
        if (StringUtils.isEmpty(schoolYear.getYearStatus()))schoolYear.setYearStatus(YEAR_STATUS_PLAN);

        // 学年状态必须命中字典 eval_year_status
        if (sztbDictMapper.existsDictValue(SztbDictTypes.YEAR_STATUS, schoolYear.getYearStatus()) == null)
            return R.fail("新增失败，学年状态非法：" + schoolYear.getYearStatus());

        // 学年号唯一（uk_year_code，唯一键不区分任何标志）
        if (schoolYearMapper.countByCode(schoolYear.getYearCode()) > 0)
            return R.fail(StringUtils.format("新增失败，学年号已存在：{}", schoolYear.getYearCode()));

        String invalid = validatePeriod(schoolYear);
        if (invalid != null)return R.fail("新增失败，" + invalid);

        boolean save = schoolYearMapper.insert(schoolYear) > 0;
        if (!save)throw new ServiceException("新增学年失败");

        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.SCHOOL_YEAR_ADD, BIZ_TYPE_YEAR,
                schoolYear.getYearId(), schoolYear.getYearCode(), null, schoolYear, false);
        log.info("学年已新增：yearId={}, yearCode={}", schoolYear.getYearId(), schoolYear.getYearCode());
        return R.to(save, null, ACTION_ADD);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> updateSchoolYear(EvalSchoolYearUpdate update) {
        EvalSchoolYear existing = selectExisting(update.getYearId());
        if (existing == null)return R.fail("编辑失败，没有此学年");

        EvalSchoolYear schoolYear = EvalSchoolYearMapping.INSTANCE.to(update);
        // 未传的字段沿用原值，避免部分更新把必填字段冲成 null
        if (StringUtils.isEmpty(schoolYear.getYearName()))schoolYear.setYearName(existing.getYearName());
        if (schoolYear.getStartDate() == null)schoolYear.setStartDate(existing.getStartDate());
        if (schoolYear.getEndDate() == null)schoolYear.setEndDate(existing.getEndDate());
        if (StringUtils.isEmpty(schoolYear.getYearStatus()))schoolYear.setYearStatus(existing.getYearStatus());

        if (sztbDictMapper.existsDictValue(SztbDictTypes.YEAR_STATUS, schoolYear.getYearStatus()) == null)
            return R.fail("编辑失败，学年状态非法：" + schoolYear.getYearStatus());

        // setCurrent 拒绝切到已归档学年，这里反过来也要挡住：不让当前学年被置为已归档，
        // 否则会出现「主时钟指向一个已归档学年」的非法状态。
        if (YEAR_STATUS_CLOSED.equals(schoolYear.getYearStatus()) && FLAG_YES.equals(existing.getIsCurrent()))
            return R.fail(StringUtils.format("编辑失败，当前学年不可置为已归档，请先切换到其它学年：{}",
                    existing.getYearCode()));

        String invalid = validatePeriod(schoolYear);
        if (invalid != null)return R.fail("编辑失败，" + invalid);

        boolean edit = schoolYearMapper.updateById(schoolYear) > 0;
        if (!edit)throw new ServiceException("编辑学年失败");

        EvalSchoolYear updated = selectExisting(update.getYearId());
        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.SCHOOL_YEAR_EDIT, BIZ_TYPE_YEAR,
                update.getYearId(), existing.getYearCode(), existing, updated, false);
        log.info("学年已编辑：yearId={}, yearCode={}, yearStatus={}", update.getYearId(), existing.getYearCode(),
                schoolYear.getYearStatus());
        return R.to(edit, null, ACTION_EDIT);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<?> setCurrent(Long yearId) {
        if (yearId == null)return R.fail("切换失败，学年ID不能为空");
        EvalSchoolYear target = selectExisting(yearId);
        if (target == null)return R.fail("切换失败，没有此学年");

        if (YEAR_STATUS_CLOSED.equals(target.getYearStatus()))
            return R.fail(StringUtils.format("切换失败，学年已归档不可再设为当前学年：{}", target.getYearCode()));
        if (FLAG_YES.equals(target.getIsCurrent()))
            return R.fail(StringUtils.format("切换失败，该学年已是当前学年：{}", target.getYearCode()));

        // 同一事务内先清零再置一，保证 is_current 全局唯一为 1（库里无唯一约束兜底）
        schoolYearMapper.clearCurrent();

        EvalSchoolYear schoolYear = new EvalSchoolYear();
        schoolYear.setYearId(yearId);
        schoolYear.setIsCurrent(FLAG_YES);
        boolean edit = schoolYearMapper.updateById(schoolYear) > 0;
        if (!edit)throw new ServiceException("切换当前学年失败");

        // 自检：切换后当前学年必须恰好一条。
        // 注意它拦的是**库里原本就有的脏数据**，**拦不住并发**：本事务的读视图在进方法时
        // 的 selectExisting 就已建立（MySQL 默认 REPEATABLE READ），并发事务之后提交的
        // 「另一个学年被置 1」本事务看不见，countCurrent() 仍会数出 1。
        // 库里 is_current 只有普通索引、没有唯一约束，并发下无兜底（改表结构需全组拍板）。
        long currentCount = schoolYearMapper.countCurrent();
        if (currentCount != 1)
            throw new ServiceException(StringUtils.format("切换当前学年失败，当前学年条数为 {}（应为 1）", currentCount));

        EvalSchoolYear updated = selectExisting(yearId);
        bizAuditService.recordChange(SztbAuditModule.BATCH, SztbAuditAction.SCHOOL_YEAR_SET_CURRENT, BIZ_TYPE_YEAR,
                yearId, target.getYearCode(), target, updated, false);
        log.info("当前学年已切换：yearId={}, yearCode={}, 原当前学年已被清零", yearId, target.getYearCode());
        return R.to(edit, null, ACTION_SET_CURRENT);
    }

    /**
     * 按ID取学年（本表无 del_flag，故无需过滤删除标志）
     *
     * @param yearId 学年ID
     * @return 学年，不存在返回 null
     */
    private EvalSchoolYear selectExisting(Long yearId) {
        if (yearId == null)return null;
        LambdaQueryWrapper<EvalSchoolYear> lqw = new LambdaQueryWrapper<>();
        lqw.eq(EvalSchoolYear::getYearId, yearId);
        lqw.last("limit 1");
        return schoolYearMapper.selectOne(lqw);
    }

    /**
     * 校验学年起止日期（BR-ACAD-01：学年为 9月1日 至 次年8月31日）
     *
     * 起止日期都可为空（允许先建学年、后补日期），但两者都填时必须有序。
     *
     * @param schoolYear 学年
     * @return 不合法的原因，合法返回 null
     */
    private String validatePeriod(EvalSchoolYear schoolYear) {
        if (schoolYear.getStartDate() != null && schoolYear.getEndDate() != null
                && !schoolYear.getStartDate().before(schoolYear.getEndDate()))
            return "学年开始日期必须早于结束日期";
        return null;
    }
}
