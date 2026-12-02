package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力差距诊断视图对象（模块 04 / T04-4）
 *
 * 「系统初拟差距诊断，负责人确认」（BR-FILL-04）的展示形态：
 * 把某一维的自评档位翻译成人话——档位标签 + 行为化描述 + 系统提示语，
 * 让负责人不必对着数字猜自己处在什么水平。
 * <p>
 * 本 Vo <b>只读</b>，确认动作走能力表批量更新接口（该接口把 confirm_flag 置 1）。
 * dimLabel 是<b>派生字段，由服务层回填</b>。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力差距诊断视图对象")
public class AbilityDiagnosisVo
{
    /** 维度 dict: eval_ability_dim */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / "
            + "enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 维度中文标签（由服务层回填） */
    @Schema(description = "维度中文标签（由服务层按字典回填）", example = "师资")
    private String dimLabel;

    /** 自评档位 1-5 */
    @Schema(description = "自评档位 1-5", example = "3")
    private Integer anchorLevel;

    /** 档位标签（由服务层回填） */
    @Schema(description = "档位标签（由服务层按当前量表版本回填）", example = "省级团队")
    private String levelLabel;

    /** 行为化描述（由服务层回填） */
    @Schema(description = "行为化描述（由服务层按当前量表版本回填）")
    private String descriptor;

    /** 系统提示语（由服务层回填） */
    @Schema(description = "系统提示语（BR-FILL-04 初拟诊断文本；档位低于提醒档位时为差距提示，否则为达标说明）")
    private String tipText;
}
