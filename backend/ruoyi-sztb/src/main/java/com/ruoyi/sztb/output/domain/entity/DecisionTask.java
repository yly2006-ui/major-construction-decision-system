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
 * 决策单行动任务 decision_task（模块 07）
 *
 * 决策单下的行动任务（谁做、什么时候做完、进度多少、佐证是什么）。
 *
 * <p>进度由专业主任自填，院长与教务处可查看但不强制审核；
 * 到期升级（{@code escalate_level}）为预留能力，当前没有扫描任务在跑。
 *
 * <p><b>并发保护</b>用「原进度 + 原状态」条件更新（{@code DecisionTaskMapper#updateProgressIfMatch}），
 * <b>不是</b> {@code lock_version} 版本号比对 —— 该列建表预留、当前不消费（全项目无写入/无 SQL 引用）。
 *
 * @author yly
 */
@Schema(description = "决策单行动任务")
@TableName("decision_task")
@Getter
@Setter
@NoArgsConstructor
public class DecisionTask extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 主键 */
    @Schema(description = "决策单行动任务ID", example = "1")
    @TableId(value = "task_id", type = IdType.AUTO)
    private Long taskId;

    /** 任务编码 */
    @Schema(description = "任务编码", example = "DT-001")
    private String taskCode;

    /** 决策单ID */
    @Schema(description = "决策单ID", example = "1")
    private Long orderId;

    /** 专业ID（冗余，跨学年滚动查询） */
    @Schema(description = "专业ID（冗余，跨学年滚动查询）", example = "1")
    private Long majorId;

    /** 学院ID（冗余） */
    @Schema(description = "学院ID（冗余）", example = "1")
    private Long collegeId;

    /** 任务标题 */
    @Schema(description = "任务标题", example = "增设数据清洗课程")
    private String title;

    /** 任务内容 */
    @Schema(description = "任务内容", example = "2027 春季学期开设《数据清洗》专业选修课")
    private String content;

    /** 任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业） */
    @Schema(description = "任务类别 dict: eval_task_category（evidence佐证 course课程 faculty师资 facility实训 enterprise企业）", example = "course")
    private String taskCategory;

    /** 责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处） */
    @Schema(description = "责任主体 dict: eval_decision_owner_type（college学院 major专业 office教务处）", example = "major")
    private String ownerType;

    /** 责任人用户ID */
    @Schema(description = "责任人用户ID")
    private Long ownerUserId;

    /** 资源来源 */
    @Schema(description = "资源来源", example = "学院教学经费")
    private String resourceSource;

    /** 时间节点 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "时间节点")
    private Date dueAt;

    /** 进度百分比 0-100 */
    @Schema(description = "进度百分比 0-100", example = "0")
    private Integer progress;

    /**
     * 状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成
     * overdue逾期 closed已归档 cancelled已取消）
     *
     * <p><b>本类不做状态流转判断</b>：除「取值必须是字典合法值」外，不校验任何迁移合法性
     * （{@code done} 改回 {@code pending} 也照存）。{@code overdue} 是<b>只读派生值</b>：
     * 后端从不写入，判据是「过截止日且未完成」（见 {@code DecisionTaskServiceImpl#selectList}
     * 的筛选翻译），不应以它落库；{@code closed} / {@code cancelled} 两个人工终态由调用方显式传入。
     *
     * <p><b>完成时间的副作用方向</b>（见 {@code DecisionTaskServiceImpl#updateProgress}）：
     * 状态<b>跃迁到</b> {@code done} 时记当前时间；<b>回退</b>到未完成态（{@code pending} /
     * {@code in_progress}）清空；改到人工终态（收尾）<b>保留</b>。
     */
    @Schema(description = "状态 dict: eval_task_status（pending待启动 in_progress进行中 done已完成 overdue逾期 closed已归档 cancelled已取消）", example = "pending")
    private String taskStatus;

    /** 生成学年 */
    @Schema(description = "生成学年", example = "1")
    private Long genYearId;

    /** 续办学年 */
    @Schema(description = "续办学年")
    private Long continueYearId;

    /** 原始任务ID（续办链路） */
    @Schema(description = "原始任务ID（续办链路）")
    private Long originTaskId;

    /** 续办轮次（1=首次生成） */
    @Schema(description = "续办轮次（1=首次生成）", example = "1")
    private Integer roundNo;

    /** 升级层级（0正常 1提醒院级 2升级校级；不自动升级） */
    @Schema(description = "升级层级（0正常 1提醒院级 2升级校级；不自动升级）", example = "0")
    private Integer escalateLevel;

    /** 最近升级时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "最近升级时间")
    private Date lastEscalateAt;

    /** 专业自查确认（1已确认） */
    @Schema(description = "专业自查确认（1已确认）", example = "0")
    private String selfConfirm;

    /** 乐观锁版本号 */
    @Schema(description = "乐观锁版本号", example = "0")
    private Integer lockVersion;

    /** 佐证附件ID */
    @Schema(description = "佐证附件ID")
    private Long evidenceFileId;

    /** 完成时间 */
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    @Schema(description = "完成时间")
    private Date finishTime;
}
