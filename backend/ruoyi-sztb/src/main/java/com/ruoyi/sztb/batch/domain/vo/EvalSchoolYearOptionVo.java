package com.ruoyi.sztb.batch.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 学年下拉项视图对象（顶部学年切换器、各页学年筛选用）
 *
 * 只带 id 与学年号两个字段，不分页：全量学年一次性下发，前端直接渲染下拉。
 * 学年号（yearCode，如 2026-2027）本身即可读，故不再冗余 yearName。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "学年下拉项")
public class EvalSchoolYearOptionVo {

    /** 学年ID */
    @Schema(description = "学年ID", example = "1")
    private Long yearId;

    /** 学年号，如 2026-2027 */
    @Schema(description = "学年号，如 2026-2027", example = "2026-2027")
    private String yearCode;
}
