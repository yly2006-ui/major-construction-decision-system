package com.ruoyi.sztb.support.domain.entity;

import java.util.Date;
import io.swagger.v3.oas.annotations.media.Schema;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.ruoyi.common.core.domain.BaseEntity;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 附件元数据对象 biz_file
 *
 * 统一附件台账：产业证据、岗位佐证、能力表佐证、异议附件、导入源文件、
 * 决策任务佐证、清单导出等 7 类业务共用一张表，通过 biz_type + biz_id 多态引用。
 *
 * 约束：
 * 1. file_url 存受控下载地址（/sztb/file/download/{fileId}），不存 /profile/** 直链；
 * 2. 附件所属提报册进入快照后禁止删除，仅可标记失效
 *    （判定依据是册子的真实定格状态，见 {@code BizFileServiceImpl#isSnapshotLocked}，
 *    不对 {@code snap_flag} 单一取值设门槛）；
 * 3. 删除一律为逻辑删除（del_flag=2），不物理删除记录。
 *
 * @author yly
 */
@Schema(description = "附件元数据（统一附件台账）")
@TableName("biz_file")
@Getter
@Setter
@NoArgsConstructor
public class BizFile extends BaseEntity
{
    private static final long serialVersionUID = 1L;

    /** 附件ID */
    @Schema(description = "附件ID", example = "10001")
    @TableId(value = "file_id", type = IdType.AUTO)
    private Long fileId;

    /** 原始文件名（自动加业务前缀，如 产业图_调研纪要_202610.pdf） */
    @Schema(description = "逻辑文件名（自动加业务前缀）", example = "产业图_调研纪要.pdf")
    private String fileName;

    /** 存储路径（profile 根目录下的相对路径，如 upload/2026/09/17/xxx.pdf） */
    @Schema(description = "存储相对路径（profile 根目录下）", example = "upload/2026/09/17/xxx.pdf")
    private String filePath;

    /** 访问地址（受控下载接口相对路径 /sztb/file/download/{fileId}） */
    @Schema(description = "受控下载地址，前端统一用它，不要用 /profile/** 直链", example = "/sztb/file/download/10001")
    private String fileUrl;

    /** 扩展名（白名单校验，参数化） */
    @Schema(description = "扩展名，白名单由参数 file.allowExt 控制", example = "pdf")
    private String fileExt;

    /** 文件大小（字节，上限参数化） */
    @Schema(description = "文件大小（字节），上限由参数 file.maxSizeMb 控制", example = "204800")
    private Long fileSize;

    /** MIME 类型 */
    @Schema(description = "MIME 类型", example = "application/pdf")
    private String mimeType;

    /** 内容校验值（SHA-256） */
    @Schema(description = "内容校验值 SHA-256，用于幂等与防篡改", example = "9f2c...")
    private String fileHash;

    /** 业务前缀 dict: eval_file_prefix */
    @Schema(description = "业务前缀，字典 eval_file_prefix", example = "产业图")
    private String bizPrefix;

    /** 业务类型 dict: eval_file_biz_type */
    @Schema(description = "业务类型，字典 eval_file_biz_type", example = "industry_evidence")
    private String bizType;

    /** 业务对象ID */
    @Schema(description = "业务对象ID，业务单据未生成时可空；当前版本无回填端点，将来启用保存后回填时再写入", example = "88")
    private Long bizId;

    /**
     * 是否已进入快照（1 是，快照后不可删）
     *
     * <p><b>本列不可单独作为禁删依据</b>：应用代码只在「上传置 '0'」与「删除读判」两处用它，
     * 没有任何业务路径会把它置 '1'——要让它生效，需要在快照冻结时反向 UPDATE 本表，
     * 且解除冻结还要成对回退，改动面太大。
     *
     * <p>禁删判定由 Service 按「附件所属提报册
     * （{@code biz_id = eval_submission.submission_id}）是否已定格」实时计算，
     * 见 {@code BizFileServiceImpl#isSnapshotLocked}；
     * 对外下发的 {@code BizFileVo.snapFlag} 也是这份实时判定的结果。
     * 本列保留作冗余加速位，等写入点补齐后即可短路上述反查。
     */
    @Schema(description = "是否已进入快照（1是 0否），进入后禁止删除。本列当前无写入点，"
            + "禁删判定与对外下发值均由服务端按提报册状态实时重算，不直接读本列", example = "0")
    private String snapFlag;

    /** 防病毒扫描结果（1 通过 0 未扫 2 异常） */
    @Schema(description = "防病毒扫描结果（1通过 0未扫描 2异常）；当前系统未接入查杀引擎，恒为 0，不代表文件安全", example = "0")
    private String virusScanFlag;

    /** 上传人 */
    @Schema(description = "上传人用户ID", example = "1")
    private Long uploaderUserId;

    /** 上传时间 */
    @Schema(description = "上传时间", example = "2026-09-17 09:30:38")
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date uploadTime;

    /** 删除标志（0 存在 2 删除） */
    @Schema(description = "删除标志（0存在 2删除），逻辑删除由服务端维护")
    private String delFlag;
}
