package com.ruoyi.sztb.fill.mapper;

import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.fill.domain.entity.EvalSubmission;
import org.springframework.stereotype.Repository;

/**
 * 专业年度提报册子 Mapper（模块 04）
 *
 * <p><b>为什么 bean 名要显式指定</b>：{@code @MapperScan("com.ruoyi.**.mapper")} 是全模块扫描，
 * 而 MyBatis-Spring 注册 mapper bean 时默认按「类名首字母小写」命名。
 * B 线快照包另有 {@code com.ruoyi.sztb.snapshot.mapper.EvalSubmissionMapper}
 * （只读 + 冻结快照时回填 snapshot_id），两者都会叫 {@code evalSubmissionMapper}，
 * 触发 ConflictingBeanDefinitionException 直接启动失败。
 * 本接口是这张表（A 线）的主 mapper，故用具名的 {@code @Repository} 钉成
 * {@code fillSubmissionMapper}，与只读接口区分开。同模块 02 的
 * {@code batch.mapper.EvalSchoolYearMapper} 是同一处坑，命名口径一致。
 *
 * <p>自定义 SQL 见 resources/mapper/fill/EvalSubmissionMapper.xml。
 *
 * @author ocy
 */
@Repository("fillSubmissionMapper")
public interface EvalSubmissionMapper extends BaseMapper<EvalSubmission>
{
    /**
     * 统计「批次+专业」是否已有册子（uk_sub_batch_major）
     *
     * 册子生成时用它做幂等判重：已存在的跳过，重复调用不会产生重复册子。
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @return 条数
     */
    long countByBatchMajor(@Param("batchId") Long batchId, @Param("majorId") Long majorId);

    /**
     * 取某编码前缀下已用掉的编码（序号逐号试探用）
     *
     * <p>编码形如 {@code FILL-CS-001-2026}，序号段只有 3 位，不能靠 max+1 ——
     * 历史册子被清理后序号会断档，max+1 会撞上中间的空缺再叠加上唯一键冲突。
     * 故一次性取回同前缀的全部编码，在内存里算出最小可用序号。
     *
     * @param codePrefix 编码前缀，形如 {@code FILL-CS-%-2026}
     * @return 已存在的完整编码列表
     */
    List<String> selectCodesByPrefix(@Param("codePrefix") String codePrefix);

    /**
     * 取批次的参评专业（册子生成的输入）
     *
     * <p>join {@code eval_batch_major} 与 {@code org_major}，只取未删除的专业。
     * 每行含 {@code majorId} / {@code collegeId} / {@code yearId} 三个键，
     * 后两个是冗余进册子的列。
     *
     * @param batchId 批次ID
     * @return 参评专业行
     */
    List<Map<String, Object>> selectScopeMajors(@Param("batchId") Long batchId);
}
