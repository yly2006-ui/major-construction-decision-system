package com.ruoyi.sztb.fill.domain.create;

import java.util.List;
import lombok.Data;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/**
 * 岗位-样本企业批量新增参数（模块 04 / T04-3）
 *
 * 本聚合刻意做成<b>批量入参</b>：一个岗位下挂样本企业是一次多选提交，
 * 逐条 POST 会在中途失败时留下半截数据；一次收全量由服务层在同一事务里差量增删，
 * 顺带重算派生列 sample_count / sample_ok_flag。
 * <p>
 * 行内只有「企业 + 佐证」两个可变内容，没有独立编辑语义，修改即删旧增新，
 * 所以本模块只提供 add / remove / list，不提供 edit，也就没有对应的 Update 参数。
 *
 * @author ocy
 */
@Data
@Schema(description = "岗位-样本企业批量新增参数")
public class PostEnterpriseBatchCreate
{
    /** 岗位行ID */
    @NotNull(message = "岗位不能为空")
    @Schema(description = "岗位行ID（fill_post_map.post_id，须属于当前册子）", example = "1")
    private Long postId;

    /** 样本企业ID列表（至少一家） */
    @NotEmpty(message = "样本企业至少要选一家")
    @Schema(description = "样本企业ID列表（dim_sample_enterprise.ent_id，至少一家；BR-FILL-03 要求 ≥3 家达标，"
            + "不足只黄标不阻断提交）", example = "[1,2,3]")
    private List<Long> entIds;
}
