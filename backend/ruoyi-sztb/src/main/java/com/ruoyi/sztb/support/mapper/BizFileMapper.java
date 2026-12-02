package com.ruoyi.sztb.support.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.support.constant.SztbFileBizTypes;
import com.ruoyi.sztb.support.domain.entity.BizFile;

/**
 * 附件元数据 Mapper
 *
 * @author yly
 */
public interface BizFileMapper extends BaseMapper<BizFile>
{
    /**
     * 按提报册聚合四图一表佐证附件（评审端「佐证附件汇总」用）
     *
     * <p><b>为什么不能只按 {@code biz_id = 册子ID} 查</b>：{@code biz_id} 的含义随
     * {@code biz_type} 变化，填报端两类佐证写的根本不是同一个东西 ——
     * <ul>
     *   <li>{@code industry_evidence}（产业图佐证）：{@code biz_id} = <b>证据行ID</b>
     *       （{@code fill_industry_evidence.evidence_id}），填报页 {@code industry.vue}
     *       上传时传的是 {@code row.evidenceId}；</li>
     *   <li>{@code ability_evidence}（能力表佐证）：{@code biz_id} = <b>册子ID</b>，
     *       与评审端口径一致。</li>
     * </ul>
     * 两者永不相等 ⇒ 按册子ID单查时产业图佐证<b>一条都查不到</b>，而能力表佐证恰好
     * 查得到，表现为「附件有时有、有时没有」。
     *
     * <p><b>产业图分支为什么不 join {@code biz_id} 而走 {@code file_id}</b>：
     * {@code fill_industry_evidence.file_id} 才是「这条佐证挂在哪家企业证据行上」的
     * 权威指针（填报页展示与下载用的都是它，表上另有 {@code idx_fie_file} 索引），
     * 而 {@code biz_id} 的口径已实证会漂移（2026-10-12 共享库：26 条产业图佐证里只有
     * 3 条的 {@code biz_id} 恰好等于某个 {@code submission_id}，纯属数字巧合）。
     * 按 {@code file_id} 回查还有个附带好处：同一附件被多行引用时不会出重复行。
     *
     * <p><b>口径边界（不要顺手扩大）</b>：
     * <ul>
     *   <li>只聚合四图一表这三类佐证；{@code decision_evidence} / {@code import_src} /
     *       {@code objection} / {@code ticket_evidence} 的 {@code biz_id} 指向别的业务对象，
     *       不在此列；</li>
     *   <li>{@code post_evidence} 当前<b>没有上传入口</b>（{@code post.vue} 已注明样本企业
     *       佐证只读），先按册子ID兜底保留分支，等真有了写入端再对齐口径；</li>
     *   <li>软删必须显式过滤：本表<b>没有</b>全局逻辑删除配置，{@code del_flag} 由各查询自带；</li>
     *   <li>不查 {@code file_path} / {@code file_hash} / {@code virus_scan_flag}：评审侧只读展示，
     *       用不到内部字段，少查一列就少一条泄漏路径。</li>
     * </ul>
     *
     * @param submissionId 册子ID
     * @return 该册子的佐证附件（仅 {@code del_flag='0'}），无附件时为空列表
     */
    @Select("select bf.file_id, bf.file_name, bf.file_url, bf.file_ext, bf.file_size, bf.mime_type, "
            + "bf.biz_prefix, bf.biz_type, bf.biz_id, bf.uploader_user_id, bf.upload_time "
            + "from biz_file bf where bf.del_flag = '0' and ("
            + "  (bf.biz_type = '" + SztbFileBizTypes.INDUSTRY_EVIDENCE + "' and bf.file_id in ("
            + "      select e.file_id from fill_industry_evidence e "
            + "      join fill_industry_map m on m.map_id = e.map_id "
            + "      where m.submission_id = #{submissionId} and e.file_id is not null))"
            + "  or (bf.biz_type in ('" + SztbFileBizTypes.ABILITY_EVIDENCE + "', '"
            + SztbFileBizTypes.POST_EVIDENCE + "') and bf.biz_id = #{submissionId})"
            + ") order by bf.biz_type, bf.file_id")
    List<BizFile> selectEvidenceFilesBySubmission(@Param("submissionId") Long submissionId);
}
