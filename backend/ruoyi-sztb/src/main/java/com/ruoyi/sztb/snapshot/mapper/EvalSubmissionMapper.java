package com.ruoyi.sztb.snapshot.mapper;

import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSubmission;

/**
 * 提报册 Mapper（A 线表 eval_submission，B 线只读）
 *
 * 唯一的写方法是 {@link #updateSnapshotId} —— 冻结快照时回填
 * {@code snapshot_id}（两阶段写入的第二次写入），这是边界约定里
 * B 线唯一允许写 A 线表的字段。除此之外不做任何写操作。
 *
 * @author yly
 */
public interface EvalSubmissionMapper extends BaseMapper<EvalSubmission>
{
    /**
     * 按ID查询册子（B 线需要的字段）
     *
     * @param submissionId 册子ID
     * @return 册子记录
     */
    @Select("select submission_id, submission_code, batch_id, year_id, major_id, college_id, "
            + "status, content_version, snapshot_id from eval_submission where submission_id = #{submissionId}")
    EvalSubmission selectById(@Param("submissionId") Long submissionId);

    /**
     * 回填快照ID（冻结快照的第二阶段写入）
     *
     * @param submissionId 册子ID
     * @param snapshotId 快照ID
     * @return 影响行数
     */
    @Update("update eval_submission set snapshot_id = #{snapshotId} where submission_id = #{submissionId}")
    int updateSnapshotId(@Param("submissionId") Long submissionId, @Param("snapshotId") Long snapshotId);

    /**
     * 清空快照ID（解除冻结，回退到可修改状态）
     *
     * @param submissionId 册子ID
     * @return 影响行数
     */
    @Update("update eval_submission set snapshot_id = null where submission_id = #{submissionId}")
    int clearSnapshotId(@Param("submissionId") Long submissionId);

    /**
     * 批量判定「这些册子是否已冻结快照」
     *
     * <p>用于附件删前校验：{@code biz_file.snap_flag} 只有「上传置 0 / 删除读判」两处，
     * 没有任何业务路径会把它置 1，因此不能拿它当禁删依据。改为按
     * {@code biz_file.biz_id = eval_submission.submission_id} 反查册子的真实状态：
     * {@code status='snapshot'} 或 {@code snapshot_id} 非空即视为已定格。
     *
     * <p><b>跨线只读</b>：A 线表，仅 SELECT。
     *
     * @param submissionIds 册子ID集合（调用方保证非空）
     * @return 已冻结的册子ID列表（未冻结的不返回）
     */
    @Select("<script>select submission_id from eval_submission where submission_id in "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " and (status = 'snapshot' or snapshot_id is not null)</script>")
    List<Long> selectFrozenSubmissionIds(@Param("ids") Collection<Long> submissionIds);
}
