package com.ruoyi.sztb.snapshot.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.snapshot.domain.entity.EvalSnapshot;

/**
 * 年度数据快照 Mapper（模块 06）
 *
 * 快照只 INSERT，故 Mapper 不暴露 update / delete ——
 * 「永不 UPDATE」在代码层面保证，不靠调用方自觉。
 *
 * @author yly
 */
public interface EvalSnapshotMapper extends BaseMapper<EvalSnapshot>
{
    /**
     * 统计同批次同专业同版本的快照条数（唯一键 uk_snap_batch_major_ver 校验用）
     *
     * @param batchId 批次ID
     * @param majorId 专业ID
     * @param snapshotVersion 快照版本号
     * @return 条数
     */
    @Select("select count(*) from eval_snapshot where batch_id = #{batchId} and major_id = #{majorId} "
            + "and snapshot_version = #{snapshotVersion}")
    long countByVersion(@Param("batchId") Long batchId, @Param("majorId") Long majorId,
            @Param("snapshotVersion") String snapshotVersion);

    /**
     * 按提报册查询快照（一册可有多版本，最新在前）
     *
     * @param submissionId 提报册ID
     * @return 快照列表
     */
    @Select("select snapshot_id, batch_id, year_id, major_id, submission_id, snapshot_version, content_version, frozen_at, rule_level, payload_hash, payload_json, create_by, create_time, update_by, update_time, remark from eval_snapshot where submission_id = #{submissionId} order by snapshot_id desc")
    List<EvalSnapshot> selectBySubmission(@Param("submissionId") Long submissionId);

    /**
     * 统计某个附件是否被任意快照的 chartSheetFiles 引用
     *
     * <p>新表格附件上传时 biz_id 为空，无法通过 {@code eval_submission.snapshot_id}
     * 反查归属；只能从快照载荷里的 fileId 反查。
     * 注意不能用 JSON_SEARCH：它只搜索字符串，fileId 是数字，必然查不到；
     * 这里先 JSON_EXTRACT 抽出 fileId 数组，再用 JSON_CONTAINS 做数字精确匹配。
     *
     * <p>{@code payload_json} 自 2026-11-02 起是 longtext（原样存证，避免 json 类型
     * 重排字节导致 hash 失效）。JSON 函数仍需 JSON 入参，故显式 {@code CAST(... AS JSON)}；
     * 外层的 {@code json_valid} 先挡掉非法文本，CAST 不会因脏数据报错。
     *
     * @param fileId 附件ID
     * @return 引用该附件的快照条数
     */
    @Select("select count(*) from eval_snapshot where json_valid(payload_json) "
            + "and json_contains(json_extract(cast(payload_json as json), '$.chartSheetFiles[*].fileId'), "
            + "cast(#{fileId} as json))")
    long countChartFileRef(@Param("fileId") Long fileId);
}
