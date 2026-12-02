package com.ruoyi.sztb.fill.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.FillAbilitySelf;
import org.springframework.stereotype.Repository;

/**
 * 能力表五维自评 Mapper（模块 04 / T04-4）
 *
 * <p>本 Mapper 的自定义 SQL 读共享字典表 dim_anchor_scale（锚点量表，<b>只读</b>）：
 * 新建自评时要取当前生效版本。
 * 自评行与量表是软引用，业务键为 (scale_version, dim_code, anchor_level)，没有物理外键，
 * 故查询可以走缓存、不需要事务。
 *
 * 自定义 SQL 见 resources/mapper/fill/FillAbilitySelfMapper.xml。
 *
 * <p><b>为什么 bean 名要显式指定</b>：{@code @MapperScan("com.ruoyi.**.mapper")} 是全模块扫描，
 * 而 MyBatis-Spring 注册 mapper bean 时默认按「类名首字母小写」命名。
 * B 线 output 包另有 {@code com.ruoyi.sztb.output.mapper.FillAbilitySelfMapper}
 * （模块 07 差异说明任务只读取档位），两者都会叫 {@code fillAbilitySelfMapper}，
 * 触发 ConflictingBeanDefinitionException 直接启动失败。
 * 本接口是这张表（A 线）的主 mapper，故用具名的 {@code @Repository} 钉成
 * {@code fillSelfMapper} —— 类名沿用表名 {@code fill_ability_self}，
 * 但 bean 名不能再叫 {@code fillAbilitySelfMapper}，只能取短形式让开。
 * 同模块 02 的 {@code batch.mapper.EvalSchoolYearMapper} 是同一处坑，命名口径一致。
 *
 * @author ocy
 */
@Repository("fillSelfMapper")
public interface FillAbilitySelfMapper extends BaseMapper<FillAbilitySelf>
{
    /**
     * 取当前生效的最大量表版本号（新建自评时的默认版本）
     *
     * <p>只认 status='0'（有效）的行；表里一行都没有时返回 null，由服务层决定兜底文案或报错。
     *
     * @return 最大 scale_version，无数据返回 null
     */
    String selectLatestScaleVersion();
}
