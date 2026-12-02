package com.ruoyi.sztb.support.convert;

import java.util.List;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.ReportingPolicy;

import com.ruoyi.sztb.common.convert.SztbMapperConfig;
import com.ruoyi.sztb.support.domain.dto.BizFileQueryDto;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;

/**
 * 业务附件（表 {@code biz_file}）的查询条件 / 实体 / 响应映射
 *
 * <p>只读聚合（对外）：文件本体由上传接口落盘并写元数据，外部不提供新增/修改入参，
 * 因此只有查询条件转换，没有 {@code toEntity(Bo)}。
 *
 * <p>附件为 B 线 08 与 A 线共用能力
 * （{@code /sztb/file/**}），故接口归 {@code support} 模块。
 *
 * <p>使用方：{@code BizFileController}
 *
 * @author yly
 */
@Mapper(config = SztbMapperConfig.class)
public interface BizFileConvert
{
    /**
     * 查询路径：查询条件 → 实体
     *
     * @param query 附件列表查询条件
     * @return 条件载体实体
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.IGNORE)
    BizFile toQueryEntity(BizFileQueryDto query);

    /**
     * 输出路径：实体 → 响应
     *
     * @param entity 附件实体
     * @return 附件响应
     */
    BizFileVo toVo(BizFile entity);

    /**
     * 输出路径：实体列表 → 响应列表
     *
     * @param list 附件实体列表
     * @return 附件响应列表
     */
    List<BizFileVo> toVoList(List<BizFile> list);
}
