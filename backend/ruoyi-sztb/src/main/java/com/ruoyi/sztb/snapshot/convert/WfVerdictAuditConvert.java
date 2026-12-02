package com.ruoyi.sztb.snapshot.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.snapshot.domain.dto.WfVerdictAuditBo;
import com.ruoyi.sztb.snapshot.domain.entity.WfVerdictAudit;
import com.ruoyi.sztb.snapshot.domain.vo.WfVerdictAuditVo;

/**
 * 审定闸门审核留痕（表 {@code wf_verdict_audit}）的入参 / 实体 / 响应映射
 *
 * <p>单向写入的留痕聚合：只有「提交闸门审核」这一个写入动作，没有独立的查询入参，
 * 闸门留痕列表按 verdictId 由 Service 直接查，因此本接口只有 {@code toEntity(Bo)}
 * 与输出方向的方法，没有 {@code toQueryEntity}。
 *
 * <p>关键映射说明：调整最终类别时，{@code finalCategory} 与 {@code adjustReason}
 * <b>不在本实体字段上直接映射</b>——它们由 Bo 携带在 {@code formalCheckJson} 里，
 * 由 Service 解析并校验「调整必填理由」后写入审定记录，映射层不作拆分。
 *
 * <p>{@code gateType}（college / college_cross / office）与审核人
 * （{@code auditorUserId} / {@code auditorDept}）由服务端按当前登录身份写入；
 * 本实体不继承 BaseEntity，只有 {@code createBy} / {@code createTime} 两个审计字段。
 *
 * <p>使用方：{@code EvalVerdictController}（提交闸门审核、查询闸门留痕）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface WfVerdictAuditConvert
{
    /**
     * 写入路径：闸门审核入参 → 实体
     *
     * @param bo 闸门审核入参
     * @return 待落库的审核留痕实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    WfVerdictAudit toEntity(WfVerdictAuditBo bo);

    /**
     * 输出路径：实体 → 响应
     *
     * <p>{@code batchName} / {@code majorName} 这些名称字段来自其它表，
     * 本实体上不存在，由 Service 回填；显式 ignore 以避免假告警。
     *
     * @param entity 审核留痕实体
     * @return 审核留痕响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "majorName", ignore = true)
    WfVerdictAuditVo toVo(WfVerdictAudit entity);

    /**
     * 输出路径：实体列表 → 响应列表（最新在前，排序由 Service 保证）
     *
     * @param list 审核留痕实体列表
     * @return 审核留痕响应列表
     */
    List<WfVerdictAuditVo> toVoList(List<WfVerdictAudit> list);
}
