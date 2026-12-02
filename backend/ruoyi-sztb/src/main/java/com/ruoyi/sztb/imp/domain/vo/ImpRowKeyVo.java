package com.ruoyi.sztb.imp.domain.vo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 导入行业务键（uk_imp_row 去掉 import_id 后的四元组）
 *
 * 用途单一且是内部用途：一次性把某学年某数据类型下**已入库**的全部键取回来，
 * 在内存里做「不覆盖既有数据」（BR-DQ-02）的比对，避免 5000 行导入时
 * 逐行查库造成的 N+1。
 *
 * 为什么不带 import_id：uk_imp_row 是 (import_id, major_id, indicator_id, data_year, dim_key)，
 * 含 import_id 意味着**跨批次同键不会撞唯一键** —— 库拦不住，只能服务层拦。
 * 所以比对时的键必须是去掉 import_id 的那四个。
 *
 * 这是内部查询结果的载体，不作为接口响应下发。
 *
 * @author ocy
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Schema(description = "导入行业务键（内部用）")
public class ImpRowKeyVo {

    /** 专业ID */
    @Schema(description = "专业ID", example = "1")
    private Long majorId;

    /** 指标ID */
    @Schema(description = "指标ID", example = "8009")
    private Long indicatorId;

    /** 数据年份 */
    @Schema(description = "数据年份", example = "2025")
    private Integer dataYear;

    /** 维度细分键 */
    @Schema(description = "维度细分键，无则为空串", example = "")
    private String dimKey;
}
