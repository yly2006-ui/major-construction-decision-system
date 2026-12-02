package com.ruoyi.sztb.output.domain.entity;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import io.swagger.v3.oas.annotations.media.Schema;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 清单解锁审批 out_list_unlock_log（模块 07）
 *
 * 清单锁定的逆向操作留痕：教务处提申请 → 分管校领导 + 教务处二级审批通过后方可解锁。
 * 只追加，不提供删除接口。
 *
 * <p><b>本类当前无任何调用方</b>：解锁走的是 {@code OutThreeListServiceImpl} 的通用状态更新，
 * 二级审批流程并未开放，清单一旦锁定即不可逆。实体与 {@code OutListUnlockLogMapper}
 * 刻意保留，将来要启用二级审批时补 Service / Controller 即可，表结构无需改动。
 * 看到「字段齐全但没有 Service」时不必误判为功能漏做。
 *
 * @author yly
 */
@Schema(description = "清单解锁审批")
@TableName("out_list_unlock_log")
@Getter
@Setter
@NoArgsConstructor
public class OutListUnlockLog extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "清单解锁审批ID", example = "1")
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 清单ID */
    @Schema(description = "清单ID", example = "1")
    private Long listId;

    /** 解锁申请理由 */
    @Schema(description = "解锁申请理由", example = "漏录软件工程专业，需补录后重新锁定")
    private String applyReason;

    /** 申请人 */
    @Schema(description = "申请人")
    private Long applyUserId;

    /** 二级审批人1（分管校领导） */
    @Schema(description = "二级审批人1（分管校领导）")
    private Long approve1UserId;

    /** 审批人1审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "审批人1审批时间")
    private Date approve1Time;

    /** 二级审批人2（教务处） */
    @Schema(description = "二级审批人2（教务处）")
    private Long approve2UserId;

    /** 审批人2审批时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "审批人2审批时间")
    private Date approve2Time;

    /** 状态 dict: eval_apply_status（pending待审批 approved已通过 rejected已驳回） */
    @Schema(description = "状态 dict: eval_apply_status（pending待审批 approved已通过 rejected已驳回）", example = "pending")
    private String approveStatus;
}
