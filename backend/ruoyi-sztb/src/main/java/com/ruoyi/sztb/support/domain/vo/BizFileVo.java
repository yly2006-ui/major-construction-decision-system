package com.ruoyi.sztb.support.domain.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Date;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 附件元数据（统一附件台账）·列表行数据（不继承 BaseEntity，不带审计字段）
 *
 * <p><b>只暴露前端确实要用的字段</b>，服务端内部字段一律不下发——
 * `file_path`（磁盘路径）、`file_hash`（内容指纹）、
 * `del_flag`（逻辑删除标志，查询已按 `del_flag=0` 过滤，前端拿到的永远是"存在"）、
 * `virus_scan_flag`（恒为"0"未扫描，若下发极易被前端误当作"已查杀"展示）均不在此列。
 *
 * <p>需要存储路径时走服务端内部（`IBizFileService.resolveAbsolutePath`），
 * 前端一律用 {@code fileUrl} 这个受控下载地址。
 *
 * @author yly
 */
@Schema(description = "附件元数据（统一附件台账）·列表行数据")
@Getter
@Setter
@NoArgsConstructor
public class BizFileVo
{
    @Schema(description = "附件ID")
    private Long fileId;

    @Schema(description = "逻辑文件名（自动加业务前缀）")
    private String fileName;

    @Schema(description = "受控下载地址，前端统一用它，不要用 /profile/** 直链")
    private String fileUrl;

    @Schema(description = "扩展名，白名单由参数 file.allowExt 控制")
    private String fileExt;

    @Schema(description = "文件大小（字节），上限由参数 file.maxSizeMb 控制")
    private Long fileSize;

    @Schema(description = "MIME 类型")
    private String mimeType;

    @Schema(description = "业务前缀，字典 eval_file_prefix")
    private String bizPrefix;

    @Schema(description = "业务类型，字典 eval_file_biz_type")
    private String bizType;

    @Schema(description = "业务对象ID，业务单据未生成时可空；当前版本无回填端点，将来启用保存后回填时再写入")
    private Long bizId;

    @Schema(description = "是否已进入快照（1是 0否），进入后禁止删除；前端据此判断删除按钮是否可用。"
            + "注意：该值由服务端按「附件所属提报册是否已定格」实时重算后下发，"
            + "不直接取自库内 snap_flag（该列无业务写入点）", example = "0")
    private String snapFlag;

    @Schema(description = "上传人用户ID")
    private Long uploaderUserId;

    @Schema(description = "上传人姓名（关联 sys_user.nick_name，仅展示用，由 Service 批量补名）", example = "吴九")
    private String uploaderName;

    @Schema(description = "上传时间")
    private Date uploadTime;
}
