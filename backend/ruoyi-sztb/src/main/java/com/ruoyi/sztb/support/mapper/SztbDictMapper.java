package com.ruoyi.sztb.support.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

/**
 * 字典查询 Mapper（只读）
 *
 * 说明：ruoyi-sztb 不依赖 ruoyi-system，字典标签在此直查 sys_dict_data，
 * 避免业务模块与系统模块产生编译期耦合；若后续团队统一改为依赖 ruoyi-system
 * 的 ISysDictTypeService，只需替换本接口的实现。
 *
 * @author yly
 */
@Repository
public interface SztbDictMapper
{
    /**
     * 按字典类型与字典值取字典标签
     *
     * @param dictType 字典类型
     * @param dictValue 字典值
     * @return 字典标签，查不到返回 null
     */
    @Select("select dict_label from sys_dict_data where dict_type = #{dictType} and dict_value = #{dictValue} and status = '0' order by dict_sort limit 1")
    String selectDictLabel(@Param("dictType") String dictType, @Param("dictValue") String dictValue);

    /**
     * 判断字典值是否在指定字典类型中存在且启用
     *
     * @param dictType 字典类型
     * @param dictValue 字典值
     * @return 存在返回 1，否则 null
     */
    @Select("select 1 from sys_dict_data where dict_type = #{dictType} and dict_value = #{dictValue} and status = '0' limit 1")
    Integer existsDictValue(@Param("dictType") String dictType, @Param("dictValue") String dictValue);

    /**
     * 取指定字典类型下全部启用的字典值
     *
     * 批量场景用它一次取回整个字典，替代循环内逐条 existsDictValue（避免 N+1）。
     *
     * @param dictType 字典类型
     * @return 字典值列表，可能为空
     */
    @Select("select dict_value from sys_dict_data where dict_type = #{dictType} and status = '0'")
    List<String> selectDictValues(@Param("dictType") String dictType);
}
