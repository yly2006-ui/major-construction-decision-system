package com.ruoyi.sztb.support.domain.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

/**
 * 附件元数据（统一附件台账）·列表查询入参（只含真实筛选字段，不含审计字段）
 *
 * @author yly
 */
@Schema(description = "附件元数据（统一附件台账）·列表查询入参")
@Getter
@Setter
@NoArgsConstructor
public class BizFileQueryDto
{
    @Schema(description = "业务对象ID，精确匹配，可空")
    private Long bizId;

    @Schema(description = "业务前缀，字典 eval_file_prefix")
    private String bizPrefix;

    @Schema(description = "业务类型，字典 eval_file_biz_type")
    private String bizType;

    @Schema(description = "逻辑文件名（自动加业务前缀）")
    private String fileName;
}
