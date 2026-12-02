package com.ruoyi.sztb.output.domain.vo;

import java.math.BigDecimal;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 三张清单条目·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "三张清单条目·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListItemVo
{
    @Schema(description = "三张清单条目ID")
    private Long itemId;

    @Schema(description = "清单ID")
    private Long listId;

    @Schema(description = "专业ID")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "学院ID（冗余）")
    private Long collegeId;

    @Schema(description = "学院名称（关联 A 线 org_college，仅展示用，由 Service 批量补名）", example = "经济与管理学院")
    private String collegeName;

    @Schema(description = "五类结论 dict: eval_verdict_category（focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整）")
    private String category;

    @Schema(description = "加权分")
    private BigDecimal score;

    @Schema(description = "清单内排序")
    private Integer rankNo;

    @Schema(description = "入清单理由（自动生成，可人工补充）")
    private String reason;

    @Schema(description = "建设/升级方向（重点强化与升级培育清单用）")
    private String direction;

    @Schema(description = "拟支持措施（重点强化清单用）")
    private String supportMeasure;

    @Schema(description = "处置方式与依据（限制撤销清单用）")
    private String disposalType;

    @Schema(description = "暂停招生命令年份（限制撤销清单用）")
    private String pauseEnrollYear;

    @Schema(description = "关联决策单ID")
    private Long decisionOrderId;
}
