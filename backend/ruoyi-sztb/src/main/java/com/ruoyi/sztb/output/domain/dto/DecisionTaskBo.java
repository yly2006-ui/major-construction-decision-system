package com.ruoyi.sztb.output.domain.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单行动任务·新增/修改入参（业务字段，主键可空，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单行动任务·新增/修改入参")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTaskBo
{
    /** 主键 */
    @Schema(description = "决策单行动任务ID", example = "1")
    private Long taskId;

    /**
     * 任务编码：可不传。
     * 传了按传入值落库（仍受 DB 唯一键约束），不传由服务端按 DT-{学年年份}-{3位序号} 生成。
     */
    @Size(max = 40, message = "任务编码最长40个字符")
    @Schema(description = "任务编码（不传自动生成，格式 DT-{学年年份}-{3位序号}）", example = "DT-2026-001")
    private String taskCode;

    @NotNull(message = "决策单ID不能为空")
    @Schema(description = "决策单ID", example = "1")
    private Long orderId;

    /**
     * 专业ID：<b>建议留空</b>，不传时从决策单冗余带出（决策单上已有 major_id，二者必然一致）。
     *
     * <p>传了就必须与决策单上的专业一致，否则服务端报错拒绝——这两个字段是决策单的冗余副本，
     * 不一致的行会让「按专业筛任务」漏掉它、按决策单筛又把它算进去，事后无从分辨哪个是对的。
     */
    @Schema(description = "专业ID（**建议留空**，由决策单带出；传了必须与决策单上的专业一致，否则报错）",
            example = "1")
    private Long majorId;

    /** 学院ID：同 {@link #majorId}，建议留空、由决策单带出。 */
    @Schema(description = "学院ID（**建议留空**，由决策单带出；传了必须与决策单上的学院一致，否则报错）",
            example = "1")
    private Long collegeId;

    @NotBlank(message = "title不能为空")
    @Size(max = 200, message = "任务标题最长200个字符")
    @Schema(description = "任务标题", example = "增设数据清洗课程")
    private String title;

    @Size(max = 1500, message = "任务内容最长1500个字符")
    @Schema(description = "任务内容", example = "2027 春季学期开设《数据清洗》专业选修课")
    private String content;

    @Size(max = 24, message = "任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业）最长24个字符")
    @Schema(description = "任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业）", example = "course")
    private String taskCategory;

    @Size(max = 20, message = "责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处）最长20个字符")
    @Schema(description = "责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处）", example = "major")
    private String ownerType;

    @Schema(description = "责任人用户ID")
    private Long ownerUserId;

    @Size(max = 200, message = "资源来源最长200个字符")
    @Schema(description = "资源来源", example = "学院教学经费")
    private String resourceSource;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "时间节点")
    private Date dueAt;

    @Schema(description = "进度百分比 0-100", example = "0")
    private Integer progress;

    @Size(max = 20, message = "状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档 cancelled已取消）最长20个字符")
    @Schema(description = "状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档 cancelled已取消）", example = "pending")
    private String taskStatus;

    /**
     * 生成学年：可不传，不传时取决策单的所属学年（任务挂在决策单下，学年天然一致）。
     */
    @Schema(description = "生成学年（不传则取决策单所属学年）", example = "1")
    private Long genYearId;

    @Schema(description = "续办学年")
    private Long continueYearId;

    @Schema(description = "原始任务ID（续办链路）")
    private Long originTaskId;

    @Schema(description = "续办轮次（1=首次生成）", example = "1")
    private Integer roundNo;

    @Schema(description = "升级层级（0正常 1提醒院级 2升级校级；不自动升级）", example = "0")
    private Integer escalateLevel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "最近升级时间")
    private Date lastEscalateAt;

    @Schema(description = "专业自查确认（1已确认）", example = "0")
    private String selfConfirm;

    @Schema(description = "乐观锁版本号", example = "0")
    private Integer lockVersion;

    @Schema(description = "佐证附件ID")
    private Long evidenceFileId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "完成时间")
    private Date finishTime;
}
