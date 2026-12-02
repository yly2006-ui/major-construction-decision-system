package com.ruoyi.sztb.output.convert;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.output.domain.entity.OutThreeListItem;
import com.ruoyi.sztb.output.domain.vo.OutThreeListItemVo;

/**
 * 三张清单条目（表 {@code out_three_list_item}）的实体 / 响应映射
 *
 * <p>只读聚合：条目由清单生成动作（服务端）写入，不对外提供新增/修改入参，
 * 因此本接口只有输出方向的方法，没有 {@code toEntity}。
 *
 * <p>使用方：{@code OutThreeListController#getInfo}（清单详情里的条目列表）
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface OutThreeListItemConvert
{
    /**
     * 输出路径：实体 → 响应
     *
     * <p><b>两个展示名称有意不映射</b>：{@code majorName} / {@code collegeName} 来自 A 线
     * {@code org_major} / {@code org_college}，本实体上不存在这些字段，由 Service 在转 VO 后按 ID
     * 批量回填（见 {@code IOutThreeListService#fillItemDisplayNames}）。
     * 这里显式 ignore 是「有意不全映射」，避免全局 WARN 策略下产生假告警。
     *
     * @param entity 清单条目实体
     * @return 清单条目响应（名称字段为空，待 Service 回填）
     */
    @Mapping(target = "majorName", ignore = true)
    @Mapping(target = "collegeName", ignore = true)
    OutThreeListItemVo toVo(OutThreeListItem entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * <p>逐元素委托 {@link #toVo(OutThreeListItem)}，展示名称同样留空待 Service 回填。
     *
     * @param list 清单条目实体列表
     * @return 清单条目响应列表
     */
    List<OutThreeListItemVo> toVoList(List<OutThreeListItem> list);
}
