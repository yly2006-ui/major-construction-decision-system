package com.ruoyi.sztb.batch.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.batch.domain.create.EvalSchoolYearCreate;
import com.ruoyi.sztb.batch.domain.query.EvalSchoolYearQuery;
import com.ruoyi.sztb.batch.domain.update.EvalSchoolYearUpdate;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearOptionVo;
import com.ruoyi.sztb.batch.domain.vo.EvalSchoolYearVo;

import java.util.List;

/**
 * 学年服务（模块 02，T02-1、BR-ACAD-01）
 *
 * 学年是全系统唯一的时间轴，is_current 是全局主时钟。主时钟只能通过 setCurrent 切换，
 * 不随新增/修改接口改动。
 *
 * 不提供删除：学年档案（含批次、快照、清单）永久保留（BR-ACAD-08）。
 *
 * 事务约定：create / updateSchoolYear / setCurrent 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IEvalSchoolYearService {

    /**
     * 查询学年列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。
     *
     * @param query 查询条件（yearCode/yearName/yearStatus/isCurrent）
     * @return 当前页数据与总数
     */
    TableDataInfo<EvalSchoolYearVo> pageQuery(EvalSchoolYearQuery query);

    /**
     * 按ID查询学年详情
     *
     * @param yearId 学年ID
     * @return 学年视图对象
     */
    R<EvalSchoolYearVo> detail(Long yearId);

    /**
     * 查询学年下拉列表（不分页，全量）
     *
     * 供前端学年切换器/筛选框使用，只返回 id 与学年号。
     * 按学年号升序，从上到下由小到大（2024-2025 → 2025-2026 → 2026-2027）。
     * 不过滤已归档学年：切换器要能回看历史学年，能否选由业务端自己判断。
     *
     * @return 学年下拉项，无数据返回空集合
     */
    List<EvalSchoolYearOptionVo> optionList();

    /**
     * 新增学年
     *
     * 学年号格式 YYYY-YYYY 且全局唯一；新增的学年一律不是当前学年（is_current=0），
     * 需要切换请调用 setCurrent。
     *
     * @param create 学年新增参数
     * @return 操作结果
     */
    R<?> create(EvalSchoolYearCreate create);

    /**
     * 修改学年
     *
     * year_code 与 is_current 不可改：前者是唯一键，后者走 setCurrent。
     *
     * @param update 学年更新参数
     * @return 操作结果
     */
    R<?> updateSchoolYear(EvalSchoolYearUpdate update);

    /**
     * 切换当前学年主时钟（BR-ACAD-01）
     *
     * 先把原当前学年清零，再把目标学年置一，两步在同一事务内完成——
     * 库里 is_current 只有普通索引、无唯一约束，唯一性靠本方法保证。
     *
     * @param yearId 目标学年ID
     * @return 操作结果
     */
    R<?> setCurrent(Long yearId);
}
