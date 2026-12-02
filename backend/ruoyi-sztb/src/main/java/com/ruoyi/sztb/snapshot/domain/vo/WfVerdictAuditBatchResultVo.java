package com.ruoyi.sztb.snapshot.domain.vo;

import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 双闸门审核·批量提交结果
 *
 * <p>批量是「逐单独立事务、允许部分成功」，所以整批不返回单一成败，
 * 而是逐单给结论 + 汇总计数：某单校验不过（跨院、状态不匹配、并发被抢占）不影响其余单。
 *
 * @author ocy
 */
@Schema(description = "双闸门审核·批量提交结果")
@Getter
@Setter
@NoArgsConstructor
public class WfVerdictAuditBatchResultVo
{
    @Schema(description = "去重后的实际处理条数（等于 results 长度）", example = "12")
    private Integer total;

    @Schema(description = "成功条数", example = "11")
    private Integer successCount;

    @Schema(description = "失败条数", example = "1")
    private Integer failCount;

    @Schema(description = "逐单结果明细，顺序与去重后的入参一致")
    private List<Item> results;

    /**
     * 批量提交的单条结果
     *
     * @author ocy
     */
    @Schema(description = "批量提交的单条结果")
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Item
    {
        @Schema(description = "审定记录ID")
        private Long verdictId;

        @Schema(description = "该单是否提交成功")
        private Boolean success;

        @Schema(description = "结果说明：成功为「审核已提交」，失败为具体原因（如「学院初审限本院」）",
                example = "学院初审限本院：该审定记录属于其他学院，不能代为初审")
        private String message;
    }
}
