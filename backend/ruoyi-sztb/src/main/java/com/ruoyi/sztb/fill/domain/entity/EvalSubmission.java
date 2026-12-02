package com.ruoyi.sztb.fill.domain.entity;

import java.util.Date;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import io.swagger.v3.oas.annotations.media.Schema;
import org.apache.ibatis.type.Alias;

/**
 * 专业年度提报册子对象 eval_submission（模块 04 / T04-1）
 *
 * 四图一表的容器，也是<b>全系统唯一的强交接点</b>：册子锁定后 A 线交棒，
 * B 线评审只读快照、不再读填报原表。
 *
 * 约束：
 * 1. (batch_id, major_id) 唯一（uk_sub_batch_major）——每专业每批次一份册子，生成器据此幂等；
 * 2. submission_code 全局唯一（uk_sub_code）——格式 FILL-{学院码}-{序号}-{学年}，序号需逐号试探；
 * 3. batch_id / year_id / major_id / college_id 均 NOT NULL，其中 college_id 是冗余列，
 *    专门给学院台账过滤与行级权限用，生成时自专业档案冗余下来；
 * 4. status 六值字典 eval_submission_status，本模块写 draft / college_audit / rejected / locked，
 *    snapshot 由 B 线冻结快照时写入；
 * 5. 本表无 del_flag——册子是留痕对象，不做逻辑删除。
 *
 * 审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * ⚠️ B 线 snapshot 包另有一个同名只读映射 {@code com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission}，
 * 只映射 9 个字段。按既定边界本表属 A 线，B 线只读且其唯一写权限是回填 snapshot_id，
 * 故此处建立完整实体不算重复。
 *
 * <p><b>但这个同名在运行期是真会炸的，必须用具名 {@code @Alias} 让开</b>：
 * {@code application.yml} 配了 {@code typeAliasesPackage: com.ruoyi.**.domain}，
 * 两个包都在扫描范围内，而 MyBatis 的别名注册表按<b>类名</b>登记、撞名直接抛
 * {@code TypeException: The alias 'EvalSubmission' is already mapped to ...}，
 * 连 {@code sqlSessionFactory} 都建不出来，应用起不来。
 * 本表属 A 线，故 A 线让开、改叫 {@code FillSubmission}；B 线的只读映射保留
 * {@code EvalSubmission} 这个名字不动。
 * <p>本模块的 XML 一律写全限定类名、不依赖别名，所以改名不影响任何映射。
 * 这条是启动验证时实测出来的（2026-09-23），此前只在 javadoc 里写了「不构成冲突」——
 * 那是按 Java 类型判的，漏掉了 MyBatis 别名这一层。
 *
 * @author ocy
 */
@Alias("FillSubmission")
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "专业年度提报册子")
@TableName("eval_submission")
public class EvalSubmission extends BaseEntity
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    @TableId(value = "submission_id", type = IdType.AUTO)
    private Long submissionId;

    /** 业务编码，如 FILL-CS-001-2026 */
    @Schema(description = "业务编码（uk_sub_code 唯一），如 FILL-CS-001-2026", example = "FILL-CS-001-2026")
    private String submissionCode;

    /** 批次ID */
    @Schema(description = "批次ID", example = "1")
    private Long batchId;

    /** 学年ID（BR-ACAD-01 强制携带） */
    @Schema(description = "学年ID（BR-ACAD-01 强制携带）", example = "1")
    private Long yearId;

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 学院ID（冗余，学院台账过滤/行级权限） */
    @Schema(description = "学院ID（冗余自专业档案，供台账过滤与行级权限）", example = "1")
    private Long collegeId;

    /** 专业负责人（填报责任人） */
    @Schema(description = "专业负责人，生成时留空，首次打开填报时认领", example = "1")
    private Long ownerUserId;

    /** 状态 dict: eval_submission_status */
    @Schema(description = "册子状态，字典 eval_submission_status：draft草稿 / submitted已提交 / "
            + "college_audit学院审核中 / rejected已驳回 / locked已锁定 / snapshot已快照", example = "draft")
    private String status;

    /** 首次提交时间 */
    @Schema(description = "首次提交时间")
    private Date submitTime;

    /** 最近一次提交时间（驳回重提会变） */
    @Schema(description = "最近一次提交时间（驳回重提会变）")
    private Date lastSubmitTime;

    /** 锁定时间（提交即锁，BR-FILL-05） */
    @Schema(description = "锁定时间（提交即锁，BR-FILL-05）")
    private Date lockTime;

    /** 被驳回次数 */
    @Schema(description = "被驳回次数", example = "0")
    private Integer rejectCount;

    /** 净编辑耗时（分钟，埋点汇总，BR-FILL-07） */
    @Schema(description = "净编辑耗时（分钟，由 eval_time_cost 三模块汇总，BR-FILL-07）", example = "0")
    private Integer elapsedMinutes;

    /** 超基准线派帮扶工单标记（1是，BR-FILL-08） */
    @Schema(description = "超填报基准线标记（1是，BR-FILL-08）", example = "0")
    private String helpFlag;

    /** 定格后指向的快照ID（B 线冻结时回填） */
    @Schema(description = "快照ID（冻结后由 B 线模块 06 回填，A 线只读）")
    private Long snapshotId;

    /** 内容版本号（每次提交+1，便于证据链回溯） */
    @Schema(description = "内容版本号（每次提交+1）", example = "1")
    private Integer contentVersion;
}
