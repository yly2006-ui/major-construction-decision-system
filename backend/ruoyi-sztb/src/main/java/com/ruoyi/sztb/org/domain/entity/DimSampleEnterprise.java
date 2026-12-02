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
 * 样本企业库对象 dim_sample_enterprise（模块 01 / T01-5、BR-ENT-01）
 *
 * 全校共享单库：教务处维护 + 批量导入 + 专业申报入库（source_type=apply）。
 * 三方复用：岗位样本企业（fill_post_enterprise）、产业证据企业（fill_industry_evidence）、
 * 专家 COI 冲突比对基准（B 线只读，BR-REV-04）。
 *
 * 约束：
 * 1. uscc（统一社会信用代码）全局唯一（uk_ent_uscc，BR-ENT-01）；
 * 2. ent_code 全局唯一（uk_ent_code），如 E-001；
 * 3. alias_names 存曾用名/别名数组（json），供 COI 模糊匹配（BR-REV-04）；
 * 4. 四个字典字段：ent_attr（eval_ent_attr）、ent_scale（eval_ent_scale）、
 *    source_type（eval_ent_source）、ent_status（eval_ent_status）。
 *
 * 本表无 del_flag 列：删除为物理删除（四级引用守卫 + 审计留痕）。
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "样本企业库（全校共享单库）")
@TableName("dim_sample_enterprise")
public class DimSampleEnterprise extends BaseEntity
{
    /** 企业ID */
    @Schema(description = "企业ID", example = "1")
    @TableId(value = "ent_id", type = IdType.AUTO)
    private Long entId;

    /** 企业编码，如 E-001 */
    @Schema(description = "企业编码（uk_ent_code 唯一），如 E-001", example = "E-001")
    private String entCode;

    /** 企业名称 */
    @Schema(description = "企业名称", example = "某某科技有限公司")
    private String entName;

    /** 统一社会信用代码（唯一键，BR-ENT-01） */
    @Schema(description = "统一社会信用代码（uk_ent_uscc 唯一，BR-ENT-01）", example = "91350100M000100Y43")
    private String uscc;

    /** 曾用名/别名数组（COI 模糊匹配用） */
    @Schema(description = "曾用名/别名数组（json），COI 模糊匹配用", example = "[\"某某软件公司\"]")
    private String aliasNames;

    /** 所属行业分类ID */
    @Schema(description = "所属行业分类ID（dim_gb_industry.gb_id）", example = "1")
    private Long gbId;

    /** 行业代码 */
    @Schema(description = "行业代码", example = "C3962")
    private String gbCode;

    /** 企业属性 dict: eval_ent_attr（dragon链上龙头 dragon_support龙头配套 normal一般） */
    @Schema(description = "企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般", example = "normal")
    private String entAttr;

    /** 规模 dict: eval_ent_scale */
    @Schema(description = "规模，字典 eval_ent_scale", example = "large")
    private String entScale;

    /** 来源 dict: eval_ent_source（office教务处维护 import导入 apply专业申报） */
    @Schema(description = "来源，字典 eval_ent_source：office教务处维护 / import导入 / apply专业申报", example = "office")
    private String sourceType;

    /** 状态 dict: eval_ent_status（active正常 inactive注销 pending待核验） */
    @Schema(description = "状态，字典 eval_ent_status：active正常 / inactive注销 / pending待核验", example = "active")
    private String entStatus;

    /** 工商核验标记（1已核验 0未核验，2.0 接第三方 API） */
    @Schema(description = "工商核验标记（1已核验 0未核验，2.0 接第三方 API）", example = "0")
    private String checkFlag;
}
