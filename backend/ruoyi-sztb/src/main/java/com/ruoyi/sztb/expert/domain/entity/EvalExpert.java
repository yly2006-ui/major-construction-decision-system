package com.ruoyi.sztb.expert.domain.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 专家档案对象 eval_expert
 *
 * 专家库主表，被企业关系、专家账号、任务分配、COI 问卷、评分等表引用。
 *
 * 约束：
 * 1. expert_code 全局唯一（uk_expert_code），留空时由服务端按 EXP-XXX 自动生成；
 * 2. 删除为逻辑删除（del_flag=2），且已参与评审的专家不允许删除，只能停用；
 * 3. 三个字典字段：expert_type（eval_expert_type）、
 *    expert_status（eval_expert_status）、source_type（eval_data_source）。
 *
 * @author yly
 */
@Schema(description = "专家档案")
@TableName("eval_expert")
@Getter
@Setter
@NoArgsConstructor
public class EvalExpert extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 专家ID */
    @Schema(description = "专家ID", example = "1")
    @TableId(value = "expert_id", type = IdType.AUTO)
    private Long expertId;

    /** 专家编码，如 EXP-001 */
    @Schema(description = "专家编码，新增时留空则自动生成", example = "EXP-001")
    private String expertCode;

    /** 姓名 */
    @Schema(description = "姓名", example = "张三")
    private String expertName;

    /** 所在单位/学校 */
    @Schema(description = "所在单位/学校", example = "某某大学")
    private String orgName;

    /** 专家类型 dict: eval_expert_type（academic校内学术 industry产业 peer兄弟院校） */
    @Schema(description = "专家类型，字典 eval_expert_type：academic校内学术 / industry产业 / peer兄弟院校", example = "industry")
    private String expertType;

    /** 职称 */
    @Schema(description = "职称", example = "教授")
    private String titleName;

    /** 专业领域 */
    @Schema(description = "专业领域", example = "计算机科学与技术")
    private String specialty;

    /** 联系电话 */
    @Schema(description = "联系电话", example = "13800000000")
    private String phone;

    /** 邮箱 */
    @Schema(description = "邮箱", example = "zhangsan@example.com")
    private String email;

    /** 来源 dict: eval_data_source（manual人工填报 import导入 auto系统直取） */
    @Schema(description = "来源，字典 eval_data_source，默认 manual", example = "manual")
    private String sourceType;

    /** 状态 dict: eval_expert_status（active启用 inactive停用 blacklist黑名单） */
    @Schema(description = "状态，字典 eval_expert_status：active启用 / inactive停用 / blacklist黑名单", example = "active")
    private String expertStatus;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
