package com.ruoyi.sztb.fill.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 能力表五维自评对象 fill_ability_self（模块 04 / T04-4）
 *
 * 「学校能力表」是四图一表的第五个组件：判断「能不能做成」。
 * 五维为师资 / 课程 / 实训 / 企业合作 / 成本，每维按锚点量表选 1-5 档并附说明与佐证。
 *
 * 约束：
 * 1. (submission_id, dim_code) 唯一（uk_fas_sub_dim）——五维各一行；
 * 2. <b>scale_version 必须落库</b>（BR-DICT-05 量表版本化）：自评与校评共用量表但版本可以不同，
 *    不存版本，事后换量表就无法复算当时的评分。本表与 dim_anchor_scale 是<b>软引用</b>，
 *    业务键为 (scale_version, dim_code, anchor_level)，没有物理外键；
 * 3. sys_tip_flag / sys_tip_text 是<b>软提醒</b>（只提醒不拦截）：档位低于参数
 *    ability.tipBelowStar 时置 1，文案由 dim_anchor_scale 的 level_label + descriptor 组装；
 * 4. confirm_flag 由专业负责人确认诊断时置 1（BR-FILL-04「系统初拟差距诊断，负责人确认」）；
 * 5. 本表无 del_flag。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "能力表五维自评")
@TableName("fill_ability_self")
public class FillAbilitySelf extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    private Long submissionId;

    /** 维度 dict: eval_ability_dim */
    @Schema(description = "维度，字典 eval_ability_dim：faculty师资 / course课程 / training实训 / "
            + "enterprise企业合作 / cost成本", example = "faculty")
    private String dimCode;

    /** 自评档位 1-5 */
    @Schema(description = "自评档位 1-5", example = "3")
    private Integer anchorLevel;

    /** 量表版本号（BR-DICT-05 必须存版本） */
    @Schema(description = "量表版本号（BR-DICT-05 必须存版本，可与校评版本不同），如 AS-1.0", example = "AS-1.0")
    private String scaleVersion;

    /** 结构化说明 */
    @Schema(description = "结构化说明（BR-FILL-04 每档要有说明 + 佐证）")
    private String descText;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID（biz_file.file_id）")
    private Long evidenceFileId;

    /** 系统提醒标记（低于提醒档位置1，只提醒不拦截） */
    @Schema(description = "系统提醒标记（1是，软提醒只提醒不拦截：档位低于参数 ability.tipBelowStar）", example = "0")
    private String sysTipFlag;

    /** 系统差距诊断初拟文本（专业负责人确认） */
    @Schema(description = "系统差距诊断初拟文本（BR-FILL-04，由锚点量表标签与描述组装）")
    private String sysTipText;

    /** 专业负责人是否已确认诊断（1是） */
    @Schema(description = "专业负责人是否已确认诊断（1是）", example = "0")
    private String confirmFlag;
}
