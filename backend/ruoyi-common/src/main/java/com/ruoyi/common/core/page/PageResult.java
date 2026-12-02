package com.ruoyi.common.core.page;

import java.io.Serializable;
import java.util.List;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 分页结果主体
 *
 * <p>配合 {@link com.ruoyi.common.core.domain.R} 使用：列表接口返回
 * {@code R<PageResult<XxxVo>>}，本类只承载「总数 + 当前页数据」，
 * 不再重复承载 code / msg。
 *
 * @author ruoyi
 */
@Schema(description = "分页结果")
@Getter
@Setter
@NoArgsConstructor
public class PageResult<T> implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 总记录数 */
    @Schema(description = "总记录数", example = "100")
    private long total;

    /** 当前页数据 */
    @Schema(description = "当前页数据")
    private List<T> rows;

    public PageResult(long total, List<T> rows)
    {
        this.total = total;
        this.rows = rows;
    }

    /**
     * 构造分页结果
     *
     * @param total 总记录数
     * @param rows 当前页数据
     * @param <T> 行数据类型
     * @return 分页结果
     */
    public static <T> PageResult<T> of(long total, List<T> rows)
    {
        return new PageResult<>(total, rows);
    }
}