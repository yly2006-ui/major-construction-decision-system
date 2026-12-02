package com.ruoyi.sztb.imp.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.imp.domain.entity.ImpBatch;
import org.springframework.stereotype.Repository;

/**
 * 导入批次 Mapper
 *
 * 本表**没有 del_flag 列**，也没有唯一键 —— 「同一份文件同年同类型不能重复上传」
 * 「同学年同类型只能有一个未驳回批次」两条约束全靠本接口的两个 count 查询在服务层兜。
 *
 * 自定义 SQL 见 resources/mapper/imp/ImpBatchMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface ImpBatchMapper extends BaseMapper<ImpBatch>
{
    /**
     * 统计同一份源文件在同一学年同一数据类型下已存在的批次数（重复上传拦截）
     *
     * 已驳回（rejected）的不算 —— 驳回的意义就是让用户改了文件重传，
     * 若把驳回的也算进去，用户第一次传错之后就再也传不了同一份文件。
     *
     * @param fileId 源文件ID
     * @param yearId 学年ID
     * @param dataType 数据类型
     * @return 条数，>0 表示该文件已导入过
     */
    long countByFileYearType(@Param("fileId") Long fileId, @Param("yearId") Long yearId,
            @Param("dataType") String dataType);

    /**
     * 统计同学年同数据类型下「在途」的批次数（同类型并行导入拦截）
     *
     * 在途 = uploaded / validating / diff_confirm。**不含 stored** —— 一批数据入库后，
     * 校验失败的行并不在 imp_row_data 里，要补齐只能再导一批；若 stored 也占名额，
     * 失败行就永远补不上。跨批的重复键由 ImpRowDataMapper#selectStoredKeys 另行拦截。
     *
     * @param yearId 学年ID
     * @param dataType 数据类型
     * @return 条数，>0 表示该学年该类型已有导入在途
     */
    long countActiveByYearType(@Param("yearId") Long yearId, @Param("dataType") String dataType);
}
