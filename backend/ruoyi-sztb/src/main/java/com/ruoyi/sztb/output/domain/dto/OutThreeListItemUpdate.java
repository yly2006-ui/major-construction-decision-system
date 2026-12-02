package com.ruoyi.sztb.output.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 清单条目补录入参（模块 07）
 *
 * <p>清单条目由「生成清单」动作自动写入专业、结论类别、加权分、排序、入清单理由，
 * 并按产业图与结论类别带出建设/升级方向、拟支持措施初稿；
 * 处置方式必须由教务处在锁定前人工选择，选「暂停招生」后暂停年份自动带出。
 * 所有字段在锁定前都可通过本入参修正。传 null 表示不改该字段，传空串表示清空。
 *
 * @author yly
 */
@Schema(description = "清单条目补录入参（锁定前可改，锁定后不可改）")
@Getter
@Setter
@NoArgsConstructor
public class OutThreeListItemUpdate
{
    @Schema(description = "入清单理由（可修正自动生成的判定依据）",
            example = "L3 加权分 3.25 对照分界线划为「转型升级」")
    private String reason;

    @Schema(description = "建设/升级方向（重点强化、升级培育清单用）", example = "面向集成电路封装测试方向升级")
    private String direction;

    @Schema(description = "拟支持措施（重点强化清单用）", example = "生均资源系数 1.2，新增 2 个产业教授岗位")
    private String supportMeasure;

    @Schema(description = "处置方式与依据（限制撤销清单用）",
            example = "暂停招生（2027）：红线触发 + 两轮整改未达效")
    private String disposalType;

    @Schema(description = "暂停招生年份（限制撤销清单用）", example = "2027")
    private String pauseEnrollYear;
}
