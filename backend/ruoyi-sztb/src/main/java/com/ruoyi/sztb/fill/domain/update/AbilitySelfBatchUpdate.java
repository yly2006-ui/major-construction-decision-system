package com.ruoyi.sztb.fill.domain.update;

import java.util.List;
import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;

/**
 * 能力表五维自评批量更新参数（模块 04 / T04-4）
 *
 * 一次提交一个册子的若干维度，(submission_id, dim_code) 唯一，服务层按维度 upsert。
 * 服务端据此重算 sysTipFlag（档位低于参数 ability.tipBelowStar 时置 1）与 sysTipText，
 * 两者都是<b>软提醒，只提醒不拦截</b>。
 *
 * @author ocy
 */
@Data
@Schema(description = "能力表五维自评批量更新参数")
public class AbilitySelfBatchUpdate
{
    /** 册子ID（隔离键） */
    @NotNull(message = "册子ID不能为空")
    @Schema(description = "册子ID（隔离键，统一回填到每一维）", example = "1")
    private Long submissionId;

    /** 自评条目列表 */
    @NotEmpty(message = "自评条目不能为空")
    @Valid
    @Schema(description = "自评条目列表（五维齐全才是完整填报，缺维由提交校验 BLOCK；本处只要求非空）")
    private List<AbilitySelfItem> dims;
}
