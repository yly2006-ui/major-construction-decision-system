package com.ruoyi.sztb.org.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 企业-产业链-环节关联对象 dim_enterprise_chain（模块 01 / BR-CHAIN-04）
 *
 * 企业挂链关系，是「每链证据企业数」实时统计的依据。
 *
 * 本表只有 create_by/create_time，没有 update_* 等审计字段，故不继承 BaseEntity；
 * create_by/create_time 带 INSERT 填充注解，由 SztbMetaObjectHandler 自动填充。
 *
 * 约束：
 * 1. uk_ec_ent_chain_link(ent_id, chain_id, link_id) 三元唯一；
 * 2. link_id=0 表示仅挂到链、未指定环节（默认值，避免唯一键对 NULL 失效）；
 * 3. ent_role 字典 eval_ent_attr（链上龙头/龙头配套/一般）。
 *
 * 删除为逻辑删除（del_flag=2），审计留痕。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "企业-产业链-环节关联")
@TableName("dim_enterprise_chain")
public class DimEnterpriseChain
{
    /** 自增主键 */
    @Schema(description = "关联ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 企业ID */
    @Schema(description = "企业ID（dim_sample_enterprise.ent_id）", example = "1")
    private Long entId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 所在环节ID（0=仅到链、未指定环节） */
    @Schema(description = "所在环节ID（dim_chain_link.link_id；0=仅到链、未指定环节）", example = "3")
    private Long linkId;

    /** 在本链环节中的角色 dict: eval_ent_attr */
    @Schema(description = "在本链环节中的角色，字典 eval_ent_attr", example = "normal")
    private String entRole;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;

    /** 创建者（存登录名 user_name，不是 user_id） */
    @Schema(description = "创建者（存登录名 user_name，不是 user_id）", example = "admin")
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @Schema(description = "创建时间", example = "2026-09-10 10:00:00")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;
}
