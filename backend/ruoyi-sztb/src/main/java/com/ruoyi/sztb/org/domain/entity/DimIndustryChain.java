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
 * 产业链库对象 dim_industry_chain（模块 01 / BR-CHAIN-01）
 *
 * 产业链主数据，产业图评审对照、企业挂链、新增链申请均围绕它。
 *
 * 约束：
 * 1. 链名+行业代码联合唯一（uk_chain_name_gb），从数据层杜绝同链多名（BR-CHAIN-01）；
 * 2. chain_code 全局唯一（uk_chain_code），如 IC-001；
 * 3. gb_id/gb_code 指向 dim_gb_industry（强制外键语义，由服务层校验）；
 * 4. link_count/major_count 为冗余计数，随环节、专业挂接同步维护（BR-CHAIN-02）；
 * 5. 三个字典字段：chain_attr（eval_chain_attr）、chain_status（eval_chain_status）、
 *    source_type（eval_chain_source）。
 *
 * 6. 删除为逻辑删除（del_flag=2），删除前做三级引用守卫（环节 / 企业挂链 / 申请单）。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链库")
@TableName("dim_industry_chain")
public class DimIndustryChain extends BaseEntity
{
    /** 产业链ID */
    @Schema(description = "产业链ID", example = "1")
    @TableId(value = "chain_id", type = IdType.AUTO)
    private Long chainId;

    /** 链编码，如 IC-001 */
    @Schema(description = "链编码（uk_chain_code 唯一），如 IC-001", example = "IC-001")
    private String chainCode;

    /** 链名 */
    @Schema(description = "链名（与 gb_code 联合唯一 uk_chain_name_gb）", example = "新一代信息技术产业链")
    private String chainName;

    /** 行业分类ID（强制外键，BR-CHAIN-01） */
    @Schema(description = "行业分类ID（dim_gb_industry.gb_id，强制外键语义）", example = "1")
    private Long gbId;

    /** 行业代码（冗余，联合唯一用） */
    @Schema(description = "行业代码（冗余，uk_chain_name_gb 联合唯一用）", example = "C3962")
    private String gbCode;

    /** 属性标签 dict: eval_chain_attr（pillar支柱 emerging新兴 normal一般） */
    @Schema(description = "属性标签，字典 eval_chain_attr：pillar支柱 / emerging新兴 / normal一般", example = "emerging")
    private String chainAttr;

    /** 链状态 dict: eval_chain_status（active生效 inactive停用） */
    @Schema(description = "链状态，字典 eval_chain_status：active生效 / inactive停用", example = "active")
    private String chainStatus;

    /** 来源 dict: eval_chain_source（office教务处建 major_apply专业提报） */
    @Schema(description = "来源，字典 eval_chain_source：office教务处建 / major_apply专业提报", example = "office")
    private String sourceType;

    /** 环节数（冗余，列表展示用） */
    @Schema(description = "环节数（冗余，列表展示用）", example = "6")
    private Integer linkCount;

    /** 关联专业数（BR-CHAIN-02 属性标签附带） */
    @Schema(description = "关联专业数（BR-CHAIN-02 属性标签附带）", example = "3")
    private Integer majorCount;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
