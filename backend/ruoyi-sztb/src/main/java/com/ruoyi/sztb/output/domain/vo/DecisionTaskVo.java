package com.ruoyi.sztb.output.domain.vo;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 决策单行动任务·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * @author yly
 */
@Schema(description = "决策单行动任务·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTaskVo
{
    @Schema(description = "决策单行动任务ID")
    private Long taskId;

    @Schema(description = "任务编码")
    private String taskCode;

    @Schema(description = "决策单ID")
    private Long orderId;

    @Schema(description = "专业ID（冗余，跨学年滚动查询）")
    private Long majorId;

    @Schema(description = "专业名称（关联 A 线 org_major，仅展示用，由 Service 批量补名）", example = "电子商务")
    private String majorName;

    @Schema(description = "学院ID（冗余）")
    private Long collegeId;

    @Schema(description = "学院名称（关联 A 线 org_college，仅展示用，由 Service 批量补名）", example = "经济与管理学院")
    private String collegeName;

    @Schema(description = "任务标题")
    private String title;

    @Schema(description = "任务内容")
    private String content;

    @Schema(description = "任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业）")
    private String taskCategory;

    @Schema(description = "责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处）")
    private String ownerType;

    @Schema(description = "责任人用户ID")
    private Long ownerUserId;

    @Schema(description = "责任人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "张三")
    private String ownerName;

    @Schema(description = "资源来源")
    private String resourceSource;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "时间节点")
    private Date dueAt;

    @Schema(description = "进度百分比 0-100")
    private Integer progress;

    @Schema(description = "状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档 cancelled已取消）")
    private String taskStatus;

    @Schema(description = "生成学年")
    private Long genYearId;

    @Schema(description = "生成学年名称（关联 A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2026-2027 学年")
    private String genYearName;

    @Schema(description = "续办学年")
    private Long continueYearId;

    @Schema(description = "续办学年名称（关联 A 线 eval_school_year，仅展示用，由 Service 批量补名）", example = "2027-2028 学年")
    private String continueYearName;

    @Schema(description = "原始任务ID（续办链路）")
    private Long originTaskId;

    @Schema(description = "续办轮次（1=首次生成）")
    private Integer roundNo;

    @Schema(description = "升级层级（0正常 1提醒院级 2升级校级；不自动升级）")
    private Integer escalateLevel;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "最近升级时间")
    private Date lastEscalateAt;

    @Schema(description = "专业自查确认（1已确认）")
    private String selfConfirm;

    @Schema(description = "乐观锁版本号")
    private Integer lockVersion;

    @Schema(description = "佐证附件ID")
    private Long evidenceFileId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "完成时间")
    private Date finishTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "创建时间（任务甘特图时间条的起点）")
    private Date createTime;
}
