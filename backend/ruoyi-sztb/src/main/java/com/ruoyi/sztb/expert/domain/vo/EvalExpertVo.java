package com.ruoyi.sztb.expert.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家档案·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * <p><b>为什么不带 {@code del_flag}</b>：查询已按 {@code del_flag=0} 过滤，
 * 前端拿到的永远是"存在"，下发只会误导前端去判一个恒定的值。
 *
 * @author yly
 */
@Schema(description = "专家档案·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpertVo
{
    @Schema(description = "专家ID")
    private Long expertId;

    @Schema(description = "专家编码，新增时留空则自动生成")
    private String expertCode;

    @Schema(description = "姓名")
    private String expertName;

    @Schema(description = "所在单位/学校")
    private String orgName;

    @Schema(description = "专家类型，字典 eval_expert_type：academic校内学术 / industry产业 / peer兄弟院校")
    private String expertType;

    @Schema(description = "职称")
    private String titleName;

    @Schema(description = "专业领域")
    private String specialty;

    @Schema(description = "联系电话")
    private String phone;

    @Schema(description = "邮箱")
    private String email;

    @Schema(description = "来源，字典 eval_data_source，默认 manual")
    private String sourceType;

    @Schema(description = "状态，字典 eval_expert_status：active启用 / inactive停用 / blacklist黑名单")
    private String expertStatus;

    @Schema(description = "COI 关系数：该专家登记的企业关系条数，服务端批量统计")
    private Integer relationCount;

    @Schema(description = "挂靠/关联企业名称（多个用、分隔，来自企业关系台账；未入库企业显示手填名称）")
    private String enterpriseNames;

    @Schema(description = "COI 状态：该专家名下全部分配单的最坏状态——hit有冲突 / cleared无冲突；无分配单为 null")
    private String coiStatus;
}
