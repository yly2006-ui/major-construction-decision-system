package com.ruoyi.sztb.support.service;

import java.util.List;
import com.ruoyi.sztb.support.domain.entity.EvalParamDef;
import com.ruoyi.sztb.support.domain.entity.EvalParamValue;
import com.ruoyi.sztb.support.domain.dto.ParamValueChangeBo;
import com.ruoyi.sztb.support.domain.vo.EvalParamValueVo;

/**
 * 参数管理端服务（参数定义/值/变更历史的维护与版本化变更）
 *
 * <p><b>为什么和 IEvalParamService 分开</b>：IEvalParamService 是业务侧只读接口，
 * 属于跨模块依赖（A 线也要读阈值）。把增删改放在同一个接口里，等于把写权限
 * 一并暴露给了所有读方。因此管理端能力单独成接口，只给「参数设置」页面用。
 *
 * <p><b>一致性约定</b>：所有写方法都是事务方法，并会写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author yly
 */
public interface IEvalParamAdminService
{
    /**
     * 查询参数定义列表
     *
     * @param query 查询条件（paramKey 模糊、paramGroup、status 精确）
     * @return 参数定义列表
     */
    List<EvalParamDef> selectDefList(EvalParamDef query);

    /**
     * 按ID查询参数定义
     *
     * @param paramId 参数ID
     * @return 参数定义，不存在返回 null
     */
    EvalParamDef selectDefById(Long paramId);

    /**
     * 新增参数定义
     *
     * 参数键在库内有唯一约束（uk_pd_key），重复会直接拒绝。
     *
     * @param def 参数定义
     * @return 影响行数
     */
    int insertDef(EvalParamDef def);

    /**
     * 修改参数定义
     *
     * 参数键不允许修改——它被 eval_param_value 与 eval_param_log 引用，
     * 改了会与已有数据对不上。确需换键请停用后新建。
     *
     * @param def 参数定义（paramId 必填）
     * @return 影响行数
     */
    int updateDef(EvalParamDef def);

    /**
     * 删除参数定义
     *
     * 防孤儿数据：只要该参数下已有参数值或变更历史，一律拒绝删除，
     * 提示改用「停用」。
     *
     * @param paramId 参数ID
     * @return 影响行数
     */
    int deleteDefById(Long paramId);

    /**
     * 查询参数值列表（含历史版本）
     *
     * @param query 查询条件（paramKey、yearId、batchId、isCurrent）
     * @return 参数值列表，按版本倒序
     */
    List<EvalParamValue> selectValueList(EvalParamValue query);

    /**
     * 查询某个参数在指定学年/批次下的版本历史
     *
     * @param paramKey 参数键
     * @param yearId 学年ID（null 视为全局 0）
     * @param batchId 批次ID（null 视为 0）
     * @return 版本列表，最新版本在前
     */
    List<EvalParamValue> selectValueHistory(String paramKey, Long yearId, Long batchId);

    /**
     * 变更参数值（版本化：旧版本退役、新版本生效，并留痕）
     *
     * 流程：参数必须存在且启用 → 按 value_type 校验新值 →
     * 旧版本 is_current 置 0、effective_to 置当前时间 → 插入新版本 →
     * 写 eval_param_log → 写 biz_audit_log。全过程单事务。
     * （1.0 不校验审批人：敏感参数变更由超管权限本身约束，多级审批属 2.0 待建链路。）
     *
     * @param bo 变更请求
     * @return 新生成的参数值版本
     */
    EvalParamValue changeValue(ParamValueChangeBo bo);

    /**
     * 为参数值响应补齐展示用名称（学年 / 批次）
     *
     * <p>按去重 ID 批量取名后原地回填，单条详情传单元素列表。
     * 名称在 A 线 {@code eval_school_year} / {@code eval_batch}，本方法不是逐行查库。
     *
     * @param rows 已由 Convert 转换完成的参数值响应列表（原地回填，不返回新集合）
     */
    void fillDisplayNames(List<EvalParamValueVo> rows);
}
