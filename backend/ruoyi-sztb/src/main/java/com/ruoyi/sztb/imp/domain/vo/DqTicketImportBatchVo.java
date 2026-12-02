package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.util.Date;
import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 脏数据工单页「导入批次」下拉选项（模块 03 / T03-4）
 *
 * <p><b>为什么单独出一个下拉接口。</b>工单列表页的「导入批次」筛选框原先读
 * {@code /sztb/imp/import/list} —— 那是一份**全校**批次清单。学院管理员 / 专业负责人
 * 的工单列表已经按本院 / 本专业收窄（{@code ImpPermissionSupport#applyTicketScope}），
 * 而筛选项没有，于是下拉里绝大多数批次一选就是空表，剩下能命中的那批还得靠翻。
 * 本 VO 是那份下拉的专用数据源：**只出「当前用户在范围内确实有工单」的批次**。
 *
 * <p><b>它不是 {@code /sztb/imp/import/list} 的替代品。</b>那个出全部批次（含一条失败行
 * 都没有的），派单弹窗要靠它选出一个还没派过单的批次；本接口只出「已有工单」的批次，
 * 拿去做派单的批次下拉会把「首次派单」的批次整个漏掉。两个下拉的用途不同，不要互换。
 *
 * <p>字段只取批次自身的展示信息，不含 {@code diffJson} 那类差异报告大字段 ——
 * 下拉要回答的是「哪一批」，不是「这批错成什么样」。
 *
 * <p><b>{@code failRows} 是全批口径</b>（{@code imp_batch} 自己的失败行数），
 * 与「本院有几张工单」不是一回事：一张工单挂的是一组同 (专业, 命中规则) 的失败行，
 * 且失败行的专业归属只有 {@code dq_ticket.major_id} 有（{@code imp_error_row} 只存 raw_json）。
 *
 * 审计字段（createBy / createTime / updateBy / updateTime）不在本 VO 中 ——
 * 按全项目查询 VO 的统一口径不下发；uploadTime 是**业务时间**（上传时点），照常下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "脏数据工单页导入批次下拉选项")
public class DqTicketImportBatchVo
{
    /** 导入批次ID（筛选框提交给 importId 的 value） */
    @Schema(description = "导入批次ID（筛选框提交给 importId）", example = "9003")
    private Long importId;

    /** 源文件名（下拉展示的 label） */
    @Schema(description = "源文件名（下拉展示用）", example = "招生数据_2026.xlsx")
    private String fileName;

    /** 数据类型 dict: eval_imp_data_type */
    @Schema(description = "数据类型，字典 eval_imp_data_type：enroll招生 / employ就业 / third_party三方评价 / hr人事基础 等", example = "enroll")
    private String dataType;

    /** 状态 dict: eval_imp_status */
    @Schema(description = "状态，字典 eval_imp_status：uploaded已上传 / validating校验中 / diff_confirm待差异确认 / stored已入库 / rejected已驳回", example = "stored")
    private String status;

    /** 本批失败行数（全批口径，不是本院口径） */
    @Schema(description = "本批失败行数（imp_batch 全批口径，不是本院口径）", example = "5")
    private Integer failRows;

    /** 上传时间（业务时间） */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss", timezone = "GMT+8")
    @Schema(description = "上传时间", example = "2026-10-08 09:12:00")
    private Date uploadTime;
}
