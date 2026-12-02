package com.ruoyi.sztb.fill.domain.vo;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力表五维自评视图对象（模块 04 / T04-4，展示用，不含审计字段）
 *
 * dimLabel 是<b>派生字段，由服务层回填</b>（查 eval_ability_dim 字典）。
 * <p>
 * 三个提示/确认字段都是服务端产物，不接受前端直改：
 * sysTipFlag 是软提醒标记（档位低于参数 ability.tipBelowStar 时置 1，<b>只提醒不拦截</b>）；
 * sysTipText 是系统初拟的差距诊断文本（按锚点量表的 levelLabel + descriptor 组装，BR-FILL-04）；
 * confirmFlag 是专业负责人是否已确认该诊断。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力表五维自评视图对象")
public class AbilitySelfVo
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    private Long id;

    /** 册子ID */
    @Schema(description = "册子ID（隔离键）", example = "1")
    private Long submissionId;

    /** 维度 dict: eval_ability_dim */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / "
            + "enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 维度中文标签（由服务层回填） */
    @Schema(description = "维度中文标签（由服务层按字典回填，前端直接展示）", example = "师资")
    private String dimLabel;

    /** 自评档位 1-5 */
    @Schema(description = "自评档位 1-5（对应 dim_anchor_scale 的锚点档位）", example = "3")
    private Integer anchorLevel;

    /** 量表版本号 */
    @Schema(description = "量表版本号（BR-DICT-05 必须存版本，可与校评版本不同），如 AS-1.0", example = "AS-1.0")
    private String scaleVersion;

    /** 结构化说明 */
    @Schema(description = "结构化说明（BR-FILL-04 每档要有说明 + 佐证）")
    private String descText;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id），单份兼容字段（= evidenceFileIds 首件）")
    private Long evidenceFileId;

    /** 佐证附件ID列表（一维多份） */
    @Schema(description = "佐证附件ID列表（一维多份，biz_file.file_id），前端据此渲染附件清单")
    private List<Long> evidenceFileIds;

    /** 系统提醒标记（1是，软提醒） */
    @Schema(description = "系统提醒标记（1是，软提醒只提醒不拦截：档位低于参数 ability.tipBelowStar），由服务端派生", example = "0")
    private String sysTipFlag;

    /** 系统差距诊断初拟文本 */
    @Schema(description = "系统差距诊断初拟文本（BR-FILL-04，由锚点量表标签与描述组装），由服务端派生")
    private String sysTipText;

    /** 专业负责人是否已确认诊断（1是） */
    @Schema(description = "专业负责人是否已确认诊断（1是）", example = "0")
    private String confirmFlag;
}
