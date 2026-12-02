package com.ruoyi.sztb.output.domain.entity;

import java.math.BigDecimal;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 三张清单条目 out_three_list_item（模块 07）
 *
 * 清单条目：一个专业一条，记录入清单理由、建设/升级方向、支持措施或处置依据。
 * 限制撤销清单用 disposal_type / pause_enroll_year 记录处置方式与暂停招生命令年份。
 *
 * @author yly
 */
@Schema(description = "三张清单条目")
@TableName("out_three_list_item")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListItem extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "三张清单条目ID", example = "1")
    @TableId(value = "item_id", type = IdType.AUTO)
    private Long itemId;

    /** 清单ID */
    @Schema(description = "清单ID", example = "1")
    private Long listId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID（冗余）", example = "1")
    private Long collegeId;

    /** 五类结论 dict: eval_verdict_category（focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整） */
    @Schema(description = "五类结论 dict: eval_verdict_category（focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整）", example = "focus")
    private String category;

    /** 加权分 */
    @Schema(description = "加权分", example = "4.20")
    private BigDecimal score;

    /** 清单内排序 */
    @Schema(description = "清单内排序", example = "1")
    private Integer rankNo;

    /** 入清单理由（自动生成，可人工补充） */
    @Schema(description = "入清单理由（自动生成，可人工补充）", example = "加权分 4.20，无红线命中")
    private String reason;

    /** 建设/升级方向（重点强化与升级培育清单用） */
    @Schema(description = "建设/升级方向（重点强化与升级培育清单用）", example = "智能软件与产业数字化")
    private String direction;

    /** 拟支持措施（重点强化清单用） */
    @Schema(description = "拟支持措施（重点强化清单用）", example = "生均资源系数 1.2")
    private String supportMeasure;

    /** 处置方式与依据（限制撤销清单用） */
    @Schema(description = "处置方式与依据（限制撤销清单用）", example = "暂停招生（2027）：红线触发+两轮整改未达效")
    private String disposalType;

    /** 暂停招生命令年份（限制撤销清单用） */
    @Schema(description = "暂停招生命令年份（限制撤销清单用）", example = "2027")
    private String pauseEnrollYear;

    /** 关联决策单ID */
    @Schema(description = "关联决策单ID")
    private Long decisionOrderId;
}
