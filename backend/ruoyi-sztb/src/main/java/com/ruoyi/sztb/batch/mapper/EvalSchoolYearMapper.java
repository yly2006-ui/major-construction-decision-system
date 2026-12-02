package com.ruoyi.sztb.batch.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.batch.domain.entity.EvalSchoolYear;
import org.springframework.stereotype.Repository;

/**
 * 学年 Mapper
 *
 * <p><b>为什么 bean 名要显式指定</b>：{@code @MapperScan("com.ruoyi.**.mapper")} 是全模块扫描，
 * 而 MyBatis-Spring 注册 mapper bean 时默认按「类名首字母小写」命名。
 * 模块 07 在 {@code com.ruoyi.sztb.output.mapper} 下另有一个同名接口
 * （清单水印只读取 year_code，跨线只读，不写库），两者都会叫 {@code evalSchoolYearMapper}，
 * 触发 ConflictingBeanDefinitionException 导致启动失败。
 * 本接口是这张表（A 线）的主 mapper，故用具名的 {@code @Repository} 把它钉成
 * {@code batchSchoolYearMapper}，与只读接口区分开。
 *
 * @author ocy
 */
@Repository("batchSchoolYearMapper")
public interface EvalSchoolYearMapper extends BaseMapper<EvalSchoolYear>
{
    /**
     * 统计学年号是否已存在（uk_year_code）
     *
     * 注意：唯一键不区分任何标志，本表也无 del_flag，故不做过滤。
     *
     * SQL 见 resources/mapper/batch/EvalSchoolYearMapper.xml。
     *
     * @param yearCode 学年号，如 2026-2027
     * @return 条数
     */
    long countByCode(@Param("yearCode") String yearCode);

    /**
     * 把当前学年的 is_current 清零（BR-ACAD-01 主时钟切换的第一步）
     *
     * 库里 is_current 只有普通索引、无唯一约束，唯一性靠
     * EvalSchoolYearServiceImpl#setCurrent 在同一事务内「先清零、再置一」保证。
     *
     * SQL 见 resources/mapper/batch/EvalSchoolYearMapper.xml。
     *
     * @return 影响行数（0 或 1）
     */
    int clearCurrent();

    /**
     * 统计当前学年条数（自己数自己，用于切换后的自检与日志）
     *
     * SQL 见 resources/mapper/batch/EvalSchoolYearMapper.xml。
     *
     * @return 条数，正常恒为 0 或 1
     */
    long countCurrent();
}
