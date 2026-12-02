package com.ruoyi.sztb.fill.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 样本企业下拉项视图对象（模块 04 填报选项）
 *
 * 产业图证据企业与岗位样本企业共用本下拉，两处都要求「从共享企业库选」（BR-ENT-04），
 * 所以下拉必须走同一个接口，不允许任何一处允许手输企业名。
 * <p>
 * uscc 一并下发是刻意的：重名企业靠统一社会信用代码区分，
 * 只给名字会让用户在下拉里选错主体，事后 COI 比对与工商核验都对不上。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "样本企业下拉项")
public class EnterpriseOptionVo
{
    /** 企业ID */
    @Schema(description = "企业ID", example = "1")
    private Long entId;

    /** 企业名称 */
    @Schema(description = "企业名称", example = "某某科技有限公司")
    private String entName;

    /** 统一社会信用代码 */
    @Schema(description = "统一社会信用代码（uk_ent_uscc 唯一，重名企业靠它区分）", example = "91350100M000100Y43")
    private String uscc;

    /** 企业属性 dict: eval_ent_attr */
    @Schema(description = "企业属性，字典 eval_ent_attr：dragon链上龙头 / dragon_support龙头配套 / normal一般", example = "normal")
    private String entAttr;
}
