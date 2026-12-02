package com.ruoyi.sztb.imp.domain.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入失败行对象 imp_error_row（模块 03 / T03-2、BR-DQ-02）
 *
 * 差异报告的明细：Excel 里每一条没通过校验的行在这里留一份原样内容，
 * 供教务处回看「为什么这行没进去」。这是「失败行不出库」的另一半 ——
 * 失败行只进本表，不进 imp_row_data。
 *
 * 约束：
 * 1. raw_json 存原始行内容（服务端 Jackson 序列化为字符串），原样留存不改写；
 * 2. rule_code 命中的是六类校验规则之一，取值见字典 eval_dq_rule；
 * 3. ticket_id 指向 dq_ticket 脏数据工单（BR-DQ-03），由
 *    {@code DqTicketServiceImpl#dispatch} 派单时回填，**一行最多挂一张工单**；
 *    为空表示「还没派单」，前端按它筛待派清单（ticketPendingFlag=1）；
 * 4. 除派单回填 ticket_id 外，本表只可追加，不提供修改与删除接口。
 *
 * 本表**不继承 BaseEntity** —— 它只有 create_time 一个时间列，没有
 * create_by / update_by / update_time / remark。继承会让 MyBatis-Plus 生成
 * 库中不存在的列（同 EvalBatchStageLog 的情况，见 sql/sztb-schema-m03-imp-ref.sql）。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入失败行")
@TableName("imp_error_row")
public class ImpErrorRow
{
    /** 自增主键 */
    @Schema(description = "自增主键", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 导入批次ID */
    @Schema(description = "导入批次ID（imp_batch.import_id）", example = "1")
    private Long importId;

    /** 源文件行号 */
    @Schema(description = "源文件行号（含表头的物理行号，便于直接定位到 Excel 的那一行）", example = "12")
    private Integer sourceRowNo;

    /** 原始行内容，JSON 字符串 */
    @Schema(description = "原始行内容（JSON 字符串，原样留存便于回看）")
    private String rawJson;

    /** 命中规则 dict: eval_dq_rule */
    @Schema(description = "命中规则，字典 eval_dq_rule：format格式 / required必填 / enum枚举 / range区间 / cross_table跨表一致 / timeliness时效", example = "enum")
    private String ruleCode;

    /** 错误说明 */
    @Schema(description = "错误说明（中文，可直接展示给用户）", example = "专业编码在专业档案中不存在：090999")
    private String errorMsg;

    /** 生成的脏数据工单ID */
    @Schema(description = "生成的脏数据工单ID（BR-DQ-03）；派单时回填，为空表示还没派单", example = "1")
    private Long ticketId;

    /** 创建时间（本表唯一的审计列，由服务端写入） */
    @Schema(description = "创建时间", example = "2026-10-08 09:12:00")
    private Date createTime;
}
