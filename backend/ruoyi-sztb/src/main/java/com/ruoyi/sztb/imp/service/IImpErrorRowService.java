package com.ruoyi.sztb.imp.service;

import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.imp.domain.query.ImpErrorRowQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpErrorRowVo;

/**
 * 导入失败行服务（模块 03 / T03-2，差异报告明细）
 *
 * **只读**：失败行只可追加，由校验引擎写入。这些行**不在** imp_row_data 里 ——
 * 这正是 BR-DQ-02「校验失败行不出库」的含义。
 *
 * @author ocy
 */
public interface IImpErrorRowService
{
    /**
     * 分页查询导入失败行
     *
     * @param query 查询条件（导入批次 / 命中规则 / 源文件行号）
     * @return 分页结果
     */
    TableDataInfo<ImpErrorRowVo> pageQuery(ImpErrorRowQuery query);
}
