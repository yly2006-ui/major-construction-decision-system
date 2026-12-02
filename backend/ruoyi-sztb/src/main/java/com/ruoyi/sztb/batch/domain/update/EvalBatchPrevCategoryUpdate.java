package com.ruoyi.sztb.batch.domain.update;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 上学年五类结论回填参数（BR-ACAD-08 结转口子）
 *
 * 1.0 已砍掉滞回带（唯一消费方），prev_category 列**仅预留、无消费方**。
 * 本接口是独立的回填入口：2.0 启用滞回带时，由上游把上学年结论灌进来。
 * 之所以不从 A 线直读 B 线的 eval_verdict / out_three_list_item，
 * 是因为包结构约定 §4.3 的跨线只读白名单只放开了参数表与附件表。
 *
 * @author ocy
 */
@Data
@Schema(description = "上学年五类结论回填参数")
public class EvalBatchPrevCategoryUpdate {

    /** 批次ID */
    @NotNull(message = "批次不能为空")
    @Schema(description = "批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 按专业逐条回填五类结论 */
    @NotEmpty(message = "回填明细不能为空")
    @Valid
    @Schema(description = "按专业逐条回填五类结论")
    private List<Item> items;

    /**
     * 单条回填明细
     *
     * 静态内部类，只在本参数内使用；字段名与实体一致，便于逐条 set。
     */
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    @Schema(description = "单条五类结论回填明细")
    public static class Item {

        /** 专业ID */
        @NotNull(message = "专业ID不能为空")
        @Schema(description = "专业ID（org_major.major_id）", example = "1")
        private Long majorId;

        /** 上学年五类结论 dict: eval_verdict_category */
        @NotBlank(message = "五类结论不能为空")
        @Size(max = 24, message = "五类结论长度不能超过 24 个字符")
        @Schema(description = "上学年五类结论，字典 eval_verdict_category：focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整",
                example = "focus")
        private String prevCategory;
    }
}
