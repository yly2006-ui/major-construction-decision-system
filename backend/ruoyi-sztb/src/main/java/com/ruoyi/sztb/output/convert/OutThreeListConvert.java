package com.ruoyi.sztb.output.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.output.domain.dto.OutThreeListBo;
import com.ruoyi.sztb.output.domain.dto.OutThreeListQueryDto;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.vo.OutThreeListVo;

/**
 * 三张清单（表 {@code out_three_list}）的入参 / 实体 / 响应映射
 *
 * <p>职责单一：只负责 out_three_list 一个聚合的字段搬运，业务规则（生成/锁定/导出登记
 * 的状态流转、清单类型校验）一律留在 {@code IOutThreeListService}。
 *
 * <p>实体与 Bo/VO 字段名一致，按名自动映射；审计字段不进 Bo/VO，由 MyBatis-Plus 自动填充。
 * 展示名称（{@code batchName} / {@code yearName}）不在本实体上，来自 A 线批次与学年表，
 * 由 Service 批量回填，详见 {@code toVo} 的方法说明。
 *
 * <p>使用方：{@code OutThreeListController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface OutThreeListConvert
{
    /**
     * 写入路径：新增/修改入参 → 实体
     *
     * <p>入参已声明 batchId / yearId 必填、listType 与 listVersion 非空（Bo 注解校验），
     * 此处不做二次校验。
     *
     * @param bo 清单新增/修改入参
     * @return 待落库的清单实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    OutThreeList toEntity(OutThreeListBo bo);

    /**
     * 查询路径：查询条件 → 实体
     *
     * <p>转换结果只作为 MP 的 WHERE 条件载体（batchId / yearId / listType / listStatus），
     * 不参与落库；分页参数走 PageHelper，不经此转换。
     *
     * @param query 清单列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    OutThreeList toQueryEntity(OutThreeListQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>两个展示名称有意不映射</b>：{@code batchName} / {@code yearName} 来自 A 线
     * {@code eval_batch} / {@code eval_school_year}，本实体上不存在这些字段，由 Service 在转 VO 后按 ID
     * 批量回填（见 {@code IOutThreeListService#fillListDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 清单实体
     * @return 清单响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "batchName", ignore = true)
    @Mapping(target = "yearName", ignore = true)
    OutThreeListVo toVo(OutThreeList entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>逐元素委托 {@link #toVo(OutThreeList)}，展示名称同样留空待 Service 回填。
     *
     * @param list 清单实体列表
     * @return 清单响应列表
     */
    List<OutThreeListVo> toVoList(List<OutThreeList> list);
}
