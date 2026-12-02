package com.ruoyi.sztb.batch.mapper;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.springframework.stereotype.Repository;

/**
 * 批次「最新快照版本号」只读查询 Mapper（模块 02，只读）
 *
 * <p><b>为什么需要它</b>：{@code eval_batch.snapshot_version}（本批次快照版本号）
 * 这一列<b>没有任何写入方</b>，前端批次列表的「快照版本」列恒显示「—」。
 * 两条路都被堵死：
 * <ul>
 *   <li>快照冻结（模块 06，B 线 {@code EvalSnapshotServiceImpl#freeze}）只写
 *       {@code eval_snapshot.snapshot_version} 并回填 {@code eval_submission.snapshot_id}，
 *       而 {@code docs/backend-package-convention.md} §四第 2 条写明
 *       「{@code eval_submission.snapshot_id} 是唯一允许 B 线写 A 线表的地方，除此之外一律只读」，
 *       它没有回写 {@code eval_batch} 的资格；</li>
 *   <li>A 线自己也造不出这个值 —— 版本号 = {@code v + 年份 + 参数 snapshot.date}，
 *       只有冻结那一刻才知道。</li>
 * </ul>
 * 于是改为「展示层兜底取值」：批次列表/详情转 VO 后，按 batchId 批量取回该批次最新一条
 * 快照的版本号补齐。表里的列仍是空的（谁来手工填过则以表里的为准）。
 *
 * <p><b>为什么单独开一个 Mapper 而不是塞进 {@link EvalBatchMapper}</b>：
 * 本接口要读的是 B 线表 {@code eval_snapshot}，与 {@code eval_batch} 这个聚合自己的增删改
 * 不在一个语义里。写法与同包 {@code fill.mapper.FillExpertScopeMapper}（读 B 线
 * {@code eval_expert_account} / {@code eval_review_assign}）、support 层 {@code OrgNameMapper}
 * 同构，故直接用 {@code @Select}，不另开 XML（{@code resources/mapper/batch/} 下的 XML
 * 按聚合组织，只放「写自己的表」那类 SQL）。
 *
 * <p><b>跨线只读纪律</b>：涉及 B 线表时只 SELECT，绝不写；也不注入 B 线 Service，
 * 避免新建一条 A→B 的 Java 依赖（与 {@code FillExpertScopeMapper} 同一口径）。
 * 本条读取已在 {@code docs/backend-package-convention.md} §四第 3 条的白名单里登记。
 *
 * <p><b>为什么取「最新一条」而不是「唯一一条」</b>：{@code eval_snapshot} 的唯一键是
 * {@code uk_snap_batch_major_ver (batch_id, major_id, snapshot_version)}，
 * 同一批次在不同专业上、或解除冻结后换日期重新冻结，都会落下<b>不同</b>的版本号。
 * {@code eval_batch.snapshot_version} 只有一列，本就装不下多个版本，
 * 「最新一条」（按 {@code snapshot_id} 最大）是这里选定的展示口径。
 *
 * @author ocy
 */
@Repository
public interface EvalBatchSnapshotRefMapper
{
    /**
     * 批量取各批次最新一条快照的版本号
     *
     * <p>子查询先按 {@code batch_id} 分组取 {@code max(snapshot_id)}，再回连原表取版本号，
     * 保证每个批次至多一行 —— 直接 {@code group by batch_id} 选版本号在
     * {@code ONLY_FULL_GROUP_BY} 下不可靠，且多版本批次会取到不确定的那一个。
     *
     * <p>批次没有任何快照时不出现在结果里（不是返回空串），调用方按「查不到就不补」处理。
     *
     * @param batchIds 批次ID集合（调用方保证非空；空集合会拼出 {@code in ()} 语法错误）
     * @return 每行含 {@code id}（批次ID）/ {@code name}（快照版本号，如 v20261130）
     */
    @Select("<script>SELECT e.batch_id AS id, e.snapshot_version AS name "
            + "FROM eval_snapshot e "
            + "JOIN (SELECT batch_id, MAX(snapshot_id) AS max_snapshot_id FROM eval_snapshot "
            + "WHERE batch_id IN "
            + "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>"
            + " GROUP BY batch_id) latest ON latest.max_snapshot_id = e.snapshot_id"
            + "</script>")
    List<Map<String, Object>> selectLatestSnapshotVersions(@Param("ids") Collection<Long> batchIds);
}
