package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimIndicatorCreate;
import com.ruoyi.sztb.org.domain.query.DimIndicatorQuery;
import com.ruoyi.sztb.org.domain.update.DimIndicatorUpdate;
import com.ruoyi.sztb.org.domain.vo.DimIndicatorVo;

/**
 * 指标字典服务（模块 01，BR-DICT-02）
 *
 * 全系统指标口径的唯一登记处：同一指标口径唯一，导入校验、红线扫描均按
 * indicator_code 引用。
 *
 * 入参约定：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 一致性约定：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimIndicatorService {

    /**
     * 查询指标列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（indicatorCode/indicatorName 模糊，direction/dataSource/status 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimIndicatorVo> pageQuery(DimIndicatorQuery query);

    /**
     * 按ID查询指标详情
     *
     * @param indicatorId 指标ID
     * @return 指标视图对象
     */
    R<DimIndicatorVo> detail(Long indicatorId);

    /**
     * 新增指标
     *
     * indicatorCode 全局唯一（uk_indicator_code）；refParamKey 指向
     * eval_param_def.param_key（B 线参数表，只读引用）。
     *
     * 归属页面（page_code）不用调用方传：未传时按 indicatorCode 的前缀判定
     * （enroll.* → P07 招生图 / employ.* → P08 就业图 …），前缀识别不出则留空、
     * 该指标不会进入任何图（不报错，记 WARN）。
     *
     * @param create 指标新增参数
     * @return 操作结果
     */
    R<?> create(DimIndicatorCreate create);

    /**
     * 修改指标（指标编码不可修改）
     *
     * 指标编码不允许修改（对外标识，被导入数据与红线参数引用）；
     * 仅更新传入的字段，未传字段保持原值。
     *
     * pageCode 属例外：**传空串同样视为「不修改」**，保留原值。它由编码前缀决定、
     * 前端不再编辑，若按空串写入会让指标从图上静默消失。
     *
     * @param update 指标更新参数
     * @return 操作结果
     */
    R<?> updateIndicator(DimIndicatorUpdate update);

    /**
     * 删除指标（逻辑删除，del_flag=2）
     *
     * 指标被导入行数据引用时不允许删除；删除动作写审计日志留痕。
     * 删除后指标编码不可复用（uk_indicator_code 不区分 del_flag）。
     *
     * @param indicatorId 指标ID
     * @return 操作结果
     */
    R<?> deleteIndicator(Long indicatorId);
}
