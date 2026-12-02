package com.ruoyi.sztb.support.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 用户业务扩展对象 sys_user_ext
 *
 * <p>存「业务身份 + 学院/专业绑定」，是 A 线模块 03/04 行级判权的<b>唯一输入</b>——
 * {@code FillPermissionSupport.currentScope()} 与 {@code ImpPermissionSupport.currentScope()}
 * 都只读本表的 {@code major_id} / {@code college_id}，<b>不读角色</b>。
 *
 * <p><b>三个必须记住的点</b>：
 * <ol>
 *   <li>{@code user_id} 是主键 → 一个用户至多一行，天然 upsert，没有"两个专业"这种状态；</li>
 *   <li>{@code major_id} 与 {@code college_id} 都为 null（或整行不存在）会被判成
 *       {@code unrestricted = true} → <b>全校可见</b>。这是给教务处/校领导准备的语义，
 *       受限角色漏绑就会踩进来；</li>
 *   <li>把 {@code major_id} 单独置 null <b>不是解绑，是提权</b>（同上）。</li>
 * </ol>
 *
 * <p>{@code user_type} 是单值列，而 {@code sys_user_role} 可多角色 →
 * "既是学院管理员又是专业负责人"在本表上表达不了（判权不受影响，展示会含糊）。
 * 取值见字典 {@code eval_user_type}。
 *
 * <p>本表无外键、无 CHECK、无触发器，绑定一致性<b>没有任何东西在兜底</b>——
 * 「{@code college_id} 必须等于该专业在 {@code org_major.college_id}」这条规则
 * 只能靠写路径自己保证（见 {@code UserMajorBindServiceImpl}）。
 *
 * <p>审计字段继承 BaseEntity，由 SztbMetaObjectHandler 自动填充。
 *
 * @author ocy
 */
@Schema(description = "用户业务扩展（业务身份 + 学院/专业绑定）")
@TableName("sys_user_ext")
@Getter
@Setter
@NoArgsConstructor
public class SysUserExt extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID（sys_user.user_id）
     *
     * <p><b>必须是 IdType.INPUT</b>：本列是主键但<b>不自增</b>，值由调用方给定（就是用户ID）。
     * 不显式声明的话，MyBatis-Plus 默认按 ASSIGN_ID 生成一个雪花值塞进来——
     * 行能插进去、日志也正常，但判权那句 {@code WHERE user_id = ?} 永远查不到，
     * <b>静默失效且极难排查</b>。
     */
    @Schema(description = "用户ID（sys_user.user_id，主键，一用户至多一行）", example = "203")
    @TableId(value = "user_id", type = IdType.INPUT)
    private Long userId;

    /** 业务身份 dict: eval_user_type */
    @Schema(description = "业务身份，字典 eval_user_type：leader校领导 / office教务处 / "
            + "college_admin学院管理员 / prof专业负责人 / expert评审专家", example = "prof")
    private String userType;

    /** 绑定学院 org_college.college_id */
    @Schema(description = "绑定学院ID（org_college.college_id）。专业负责人由专业反推填入，"
            + "是冗余副本，不参与判权", example = "1")
    private Long collegeId;

    /** 绑定专业 org_major.major_id */
    @Schema(description = "绑定专业ID（org_major.major_id）——判权只认这一列", example = "1")
    private Long majorId;

    /** 绑定专家 eval_expert.expert_id（评审专家专用） */
    @Schema(description = "绑定专家ID（eval_expert.expert_id，仅评审专家有值）", example = "1")
    private Long expertId;

    /** 绑定批次 eval_batch.batch_id（评审专家专用） */
    @Schema(description = "绑定批次ID（eval_batch.batch_id，仅评审专家有值）", example = "1")
    private Long bindBatchId;

    /** 账号来源 */
    @Schema(description = "账号来源：manual人工建号 / batch_auto批量建号", example = "manual")
    private String accountSource;

    /** 失效时间 */
    @Schema(description = "失效时间")
    private Date expireAt;

    /** 停用时间 */
    @Schema(description = "停用时间")
    private Date disabledAt;
}
