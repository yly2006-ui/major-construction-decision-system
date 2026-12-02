package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 专业档案对象 org_major（模块 01 / T01-2）
 *
 * 全校专业主档案（46 个建档 / 41 个参评）。评审对象、清单条目归属均引用本表。
 *
 * 约束：
 * 1. major_code 全局唯一（uk_major_code），存国家专业目录编码如 080901；
 * 2. major_status（在招/暂停/撤销）与 eval_flag（是否参评）语义分离——
 *    暂停招生专业可建档但不参评（T01-2）；
 * 3. college_id 指向 org_college，非物理外键，由服务层校验；
 * 4. 两个字典字段：major_status（eval_major_status）、degree_type（eval_degree_type）；
 * 5. 删除为逻辑删除（del_flag=2）。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业档案")
@TableName("org_major")
public class OrgMajor extends BaseEntity
{
    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    @TableId(value = "major_id", type = IdType.AUTO)
    private Long majorId;

    /** 国家专业目录编码，如 080901 */
    @Schema(description = "国家专业目录编码（uk_major_code 唯一），如 080901", example = "080901")
    private String majorCode;

    /** 专业名称 */
    @Schema(description = "专业名称", example = "计算机科学与技术")
    private String majorName;

    /** 所属学院 org_college.college_id */
    @Schema(description = "所属学院ID（org_college.college_id）", example = "1")
    private Long collegeId;

    /** 学制（年），本科 4 */
    @Schema(description = "学制（年），本科 4", example = "4")
    private Integer schoolingYear;

    /** 设立年份 */
    @Schema(description = "设立年份", example = "2006")
    private Integer setupYear;

    /** 专业状态 dict: eval_major_status（active在招 paused暂停 revoked撤销） */
    @Schema(description = "专业状态，字典 eval_major_status：active在招 / paused暂停 / revoked撤销", example = "active")
    private String majorStatus;

    /** 是否参与本学年评审（1是 0否）；暂停招生专业可建档不参评 */
    @Schema(description = "是否参与本学年评审（1是 0否），暂停招生专业可建档不参评", example = "1")
    private String evalFlag;

    /** 授予学位 dict: eval_degree_type */
    @Schema(description = "授予学位，字典 eval_degree_type", example = "engineering")
    private String degreeType;

    /** 是否新设专业（1是）——分层抽评风险分输入 */
    @Schema(description = "是否新设专业（1是），分层抽评风险分输入", example = "0")
    private String isNewFlag;

    /** 排序号 */
    @Schema(description = "排序号", example = "1")
    private Integer sortNo;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
