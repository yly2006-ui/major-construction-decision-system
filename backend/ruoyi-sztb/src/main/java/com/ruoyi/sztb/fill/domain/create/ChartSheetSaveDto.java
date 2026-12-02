package com.ruoyi.sztb.fill.domain.create;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 产业图 / 岗位图表格整表保存入参（模块 04 · 2026-11-01 甲方需求）
 *
 * <p>语义是「整表声明」而不是增量：{@code payloadJson} 就是用户看到的这一整张表，
 * 服务端存下来即可，不做差集、不做行级合并——因为表格没有「行 id 落库」这一层，
 * 行的身份由 JSON 里的 {@code rowId} 自己携带（前端生成，后端只当字符串存）。
 *
 * <p>{@code version} 的三种取法：
 * <ul>
 *   <li>不传 / 传 0 —— 当作首次保存，仅在库中无行时成功，库中已有行会被判为冲突；</li>
 *   <li>传打开时拿到的版本号 —— 正常并发保护；</li>
 *   <li>与库中版本不一致 —— 返回「数据已被他人修改，请刷新后重试」，不覆盖。</li>
 * </ul>
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "产业图/岗位图表格保存入参")
public class ChartSheetSaveDto
{
    /** 册子ID */
    @Schema(description = "册子ID", example = "1")
    @NotNull(message = "册子ID不能为空")
    private Long submissionId;

    /** 表格类型：industry=产业图 / post=岗位图 */
    @Schema(description = "表格类型：industry=产业图 / post=岗位图", example = "industry")
    @NotBlank(message = "表格类型不能为空")
    @Size(max = 16, message = "表格类型长度不能超过 16 个字符")
    private String sheetType;

    /** 整张表的 JSON */
    @Schema(description = "整张表的 JSON：{columns:[],rows:[{rowId,stage,name,cells:{...}}]}",
            example = "{\"columns\":[],\"rows\":[]}")
    @NotBlank(message = "表格内容不能为空")
    private String payloadJson;

    /** 乐观锁版本（打开时拿到的版本号；新增传 null 或 0） */
    @Schema(description = "乐观锁版本（打开时拿到的版本号；新增传 null 或 0）", example = "3")
    private Integer version;
}
