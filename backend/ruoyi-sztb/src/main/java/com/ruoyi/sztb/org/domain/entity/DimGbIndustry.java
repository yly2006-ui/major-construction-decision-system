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
 * GB/T 4754 行业分类对象 dim_gb_industry（模块 01 / BR-DICT-04）
 *
 * 门类/大类两级行业分类字典，产业链、样本企业均挂接本表。
 *
 * 本表只有 create_time，没有 create_by/update_* 等审计字段，故不继承 BaseEntity；
 * create_time 带 INSERT 填充注解，由 SztbMetaObjectHandler 自动填充。
 *
 * 约束：
 * 1. gb_code 全局唯一（uk_gb_code），如 C3962；
 * 2. gb_level 字典 eval_gb_level（section门类 division大类），大类经 parent_id 挂门类。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "GB/T 4754 行业分类（门类/大类两级）")
@TableName("dim_gb_industry")
public class DimGbIndustry
{
    /** 自增主键 */
    @Schema(description = "行业分类ID", example = "1")
    @TableId(value = "gb_id", type = IdType.AUTO)
    private Long gbId;

    /** GB/T 4754 行业代码，如 C3962 */
    @Schema(description = "GB/T 4754 行业代码（uk_gb_code 唯一），如 C3962", example = "C3962")
    private String gbCode;

    /** 行业名称 */
    @Schema(description = "行业名称", example = "计算机、通信和其他电子设备制造业")
    private String gbName;

    /** 层级 dict: eval_gb_level（section门类 division大类） */
    @Schema(description = "层级，字典 eval_gb_level：section门类 / division大类", example = "division")
    private String gbLevel;

    /** 父级ID（大类挂门类） */
    @Schema(description = "父级ID（大类挂门类）", example = "1")
    private Long parentId;

    /** 状态（0正常 1停用） */
    @Schema(description = "状态（0正常 1停用）", example = "0")
    private String status;

    /** 删除标志（0存在 2删除） */
    @Schema(description = "删除标志（0存在 2删除），由服务端维护，不通过接口修改")
    private String delFlag;

    /** 创建时间 */
    @Schema(description = "创建时间", example = "2026-09-10 10:00:00")
    @TableField(fill = FieldFill.INSERT)
    private Date createTime;
}
