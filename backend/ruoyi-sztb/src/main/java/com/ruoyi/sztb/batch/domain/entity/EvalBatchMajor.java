package com.ruoyi.sztb.batch.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 批次参评专业范围对象 eval_batch_major（模块 02 / T02-5）
 *
 * 回答「这一个批次里哪些专业要参评」。是填报期的进度分母（T04-1 按本表逐个专业生成册子）、
 * 台账的过滤基数（冗余 year_id / college_id 免 join），也是 org_major 删除守卫的依据
 * （OrgMajorMapper#countBatchMajor 已在本表上做校验）。
 *
 * 与 org_major.eval_flag 的区别：eval_flag 是**学年级**的粗标记，本表是**批次级**的范围，
 * 专项批次可以只圈部分专业；in_scope_flag 允许「列进范围但本次不评」。
 *
 * 约束：
 * 1. (batch_id, major_id) 联合唯一（uk_bm_batch_major）；
 * 2. batch_id 指向 eval_batch，year_id / college_id 为冗余字段（分别来自批次与专业档案）；
 * 3. prev_category 存**上学年五类结论**（字典 eval_verdict_category），是 2.0 滞回带的输入
 *    （BR-VERDICT-03）。1.0 已砍掉滞回带，本列**仅预留、当前无消费方**，由
 *    EvalBatchMajorServiceImpl#updatePrevCategory 独立回填；
 * 4. 表**无 del_flag 列**，不提供删除 —— 排除某专业用 in_scope_flag='0'（idx_bm_scope 即为此建）。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "批次参评专业范围")
@TableName("eval_batch_major")
public class EvalBatchMajor extends BaseEntity
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 批次ID */
    @Schema(description = "批次ID（eval_batch.batch_id）", example = "1")
    private Long batchId;

    /** 学年ID（冗余，便于台账过滤） */
    @Schema(description = "学年ID（冗余自批次，便于台账过滤）", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID（org_major.major_id）", example = "1")
    private Long majorId;

    /** 学院ID（冗余，学院台账过滤） */
    @Schema(description = "学院ID（冗余自专业档案，学院台账过滤）", example = "1")
    private Long collegeId;

    /** 是否纳入本批次评审（1是 0否） */
    @Schema(description = "是否纳入本批次评审（1是 0否）；排除某专业用 0，不用删除", example = "1")
    private String inScopeFlag;

    /** 上学年五类结论 dict: eval_verdict_category（滞回带输入，BR-VERDICT-03） */
    @Schema(description = "上学年五类结论，字典 eval_verdict_category：focus重点强化 / transform转型升级 / cross交叉融合 / incubating培育观察 / restructure结构调整；1.0 仅预留不消费", example = "focus")
    private String prevCategory;
}
