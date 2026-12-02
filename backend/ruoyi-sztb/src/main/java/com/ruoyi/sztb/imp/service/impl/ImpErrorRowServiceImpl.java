package com.ruoyi.sztb.imp.service.impl;

import java.util.List;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.github.pagehelper.PageInfo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.sztb.imp.domain.entity.ImpErrorRow;
import com.ruoyi.sztb.imp.domain.query.ImpErrorRowQuery;
import com.ruoyi.sztb.imp.domain.vo.ImpErrorRowVo;
import com.ruoyi.sztb.imp.mapper.ImpErrorRowMapper;
import com.ruoyi.sztb.imp.mapping.ImpErrorRowMapping;
import com.ruoyi.sztb.imp.service.IImpErrorRowService;

/**
 * 导入失败行服务实现（模块 03 / T03-2，差异报告明细）
 *
 * 只读。这些行**不在** imp_row_data 里 —— 这正是 BR-DQ-02「校验失败行不出库」的含义，
 * 也是需求 3.10.3 验收标准「差异报告列明」的落点。
 *
 * @author ocy
 */
@Service
public class ImpErrorRowServiceImpl implements IImpErrorRowService {

    /** 是否标记：是 */
    private static final String FLAG_YES = "1";

    @Autowired
    private ImpErrorRowMapper errorRowMapper;

    @Override
    public TableDataInfo<ImpErrorRowVo> pageQuery(ImpErrorRowQuery query) {
        ImpErrorRowQuery condition = query == null ? new ImpErrorRowQuery() : query;
        LambdaQueryWrapper<ImpErrorRow> lqw = new LambdaQueryWrapper<>();
        lqw.eq(condition.getImportId() != null, ImpErrorRow::getImportId, condition.getImportId());
        lqw.eq(StringUtils.isNotEmpty(condition.getRuleCode()), ImpErrorRow::getRuleCode,
                condition.getRuleCode());
        lqw.eq(condition.getSourceRowNo() != null, ImpErrorRow::getSourceRowNo,
                condition.getSourceRowNo());
        // 看某张工单挂了哪些失败行（工单详情页的明细）
        lqw.eq(condition.getTicketId() != null, ImpErrorRow::getTicketId, condition.getTicketId());
        // BR-DQ-03 的工单派发口径：只处理还没生成工单的失败行。
        // ticket_id 由 DqTicketServiceImpl#dispatch 回填，传 1 就是「待派清单」。
        // 与 ticketId 同时传时两个条件都生效（查「这张工单下的未派单行」显然查不到东西），
        // 故调用方二选一，别一起传。
        lqw.isNull(FLAG_YES.equals(condition.getTicketPendingFlag()), ImpErrorRow::getTicketId);
        // 按源文件行号排，与用户在 Excel 里从上往下看的顺序一致
        lqw.orderByAsc(ImpErrorRow::getSourceRowNo);
        lqw.orderByAsc(ImpErrorRow::getId);

        // 调用方已 startPage 时，selectList 返回的是携带 total 的 PageHelper Page；
        // MapStruct 转换会产生新的 ArrayList，total 会随之丢失，故在转换前先取出。
        List<ImpErrorRow> list = errorRowMapper.selectList(lqw);
        long total = new PageInfo<>(list).getTotal();// 可以拿到原始的总条数

        List<ImpErrorRowVo> impErrorRowVos = ImpErrorRowMapping.INSTANCE.to(list);
        TableDataInfo<ImpErrorRowVo> table = new TableDataInfo<>(impErrorRowVos, total);
        return table;
    }
}
