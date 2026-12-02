package com.ruoyi.sztb.imp.mapping;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.factory.Mappers;
import com.ruoyi.sztb.imp.domain.create.ImpBatchCreate;
import com.ruoyi.sztb.imp.domain.entity.ImpBatch;
import com.ruoyi.sztb.imp.domain.vo.DqTicketImportBatchVo;
import com.ruoyi.sztb.imp.domain.vo.ImpBatchVo;

/**
 * 导入批次对象转换
 *
 * 纯同名映射，字段名一致即可，不写 @Mapping。
 * 解析结果类字段（status / step / total_rows / ok_rows / fail_rows / diff_json）
 * 与四个业务时点都不在 Create 里 —— 它们由服务端按四步流程写，映射时天然为 null。
 *
 * 出参不止 ImpBatchVo：脏数据工单页的批次下拉（DqTicketImportBatchVo）也是本实体的
 * 一个投影，同一批字段没必要为它单开一个 MapStruct 接口，故一并放在这里。
 *
 * @author ocy
 */
@Mapper
public interface ImpBatchMapping {

    ImpBatchMapping INSTANCE = Mappers.getMapper(ImpBatchMapping.class);

    ImpBatch to(ImpBatchCreate create);

    ImpBatchVo to(ImpBatch impBatch);

    List<ImpBatchVo> to(List<ImpBatch> impBatches);

    /**
     * 投影成脏数据工单页的批次下拉选项：只带批次自身的展示字段
     *
     * @param impBatches 批次列表
     * @return 下拉选项列表
     */
    List<DqTicketImportBatchVo> toImportBatchOptions(List<ImpBatch> impBatches);
}
