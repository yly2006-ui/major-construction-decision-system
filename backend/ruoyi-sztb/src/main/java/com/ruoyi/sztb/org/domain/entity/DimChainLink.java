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
 * 产业链环节对象 dim_chain_link（模块 01 / BR-CHAIN-02）
 *
 * 产业链环节序列。环节名由所属链**自定义**，不是全校共用一套受控节点 ——
 * 如 6001 集成电路设计产业链是 芯片设计/EDA工具与IP/晶圆制造/封装测试/应用方案集成，
 * 6007 智能装备制造产业链是 关键零部件/整机制造/集成服务。link_code 是链内位置码
 * （L-01、L-02…），链路条按 link_order 展示。
 *
 * stage_level 标记环节落在上/中/下游哪一段，供岗位图第一列按链段分组。由教务处在环节
 * 维护界面配置，**不按 link_order 硬划段** —— 各链环节数不等（3 条与 5 条都有），
 * 固定「前几条算上游」换条链就错。为空表示尚未配置，读取方需自行兜底。
 *
 * 约束：
 * 1. 同链内环节名唯一（uk_link_chain_name）；
 * 2. uk_link_chain_link(chain_id, link_id) 供复合外键语义使用：保证「环节属于所选链」；
 * 3. chain_id 指向 dim_industry_chain，非物理外键，由服务层校验。
 *
 * 删除为逻辑删除（del_flag=2），删除前做引用守卫（企业挂链）。
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业链环节序列")
@TableName("dim_chain_link")
public class DimChainLink extends BaseEntity
{
    /** 环节ID */
    @Schema(description = "环节ID", example = "1")
    @TableId(value = "link_id", type = IdType.AUTO)
    private Long linkId;

    /** 产业链ID */
    @Schema(description = "产业链ID（dim_industry_chain.chain_id）", example = "1")
    private Long chainId;

    /** 环节编码（链内位置码，如 L-01，非受控节点码） */
    @Schema(description = "环节编码（链内位置码，如 L-01；同一链内不重复）", example = "L-01")
    private String linkCode;

    /** 环节名称 */
    @Schema(description = "环节名称（同链内唯一 uk_link_chain_name，由链自定义）", example = "晶圆制造")
    private String linkName;

    /** 环节序号（链路条展示顺序） */
    @Schema(description = "环节序号（链路条展示顺序）", example = "1")
    private Integer linkOrder;

    /** 链段层级（up上游 / mid中游 / down下游；空=未配置） */
    @Schema(description = "链段层级 dict: eval_chain_stage（up上游 mid中游 down下游），为空表示尚未配置", example = "mid")
    private String stageLevel;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;
}
