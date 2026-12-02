package com.ruoyi.sztb.support.service;

import java.util.List;
import org.springframework.web.multipart.MultipartFile;
import com.ruoyi.sztb.support.domain.entity.BizFile;
import com.ruoyi.sztb.support.domain.vo.BizFileVo;

/**
 * 附件服务接口
 *
 * 统一附件台账：上传、受控下载、查询、逻辑删除（进快照后不可删）。
 *
 * 一致性约定：uploadFile 与 deleteBizFileById 均为事务方法，内部会调用
 * IBizAuditService 写审计（该服务以 MANDATORY 传播，必须依附调用方事务）。
 * 因此调用方不要在这两个方法外层再包一层需要独立提交的逻辑。
 *
 * @author yly
 */
public interface IBizFileService
{
    /**
     * 上传附件并落 biz_file 台账
     *
     * 校验顺序：文件非空 → 大小（参数 file.maxSizeMb）→ 扩展名（参数 file.allowExt）
     * → 业务类型/前缀字典合法性 → SHA-256 → 幂等检查 → 存盘 → 落库 → 写审计。
     *
     * 整个过程在单个事务内完成；落盘后任一步失败都会补偿删除已落盘文件。
     *
     * @param file 上传文件
     * @param bizPrefix 业务前缀（字典 eval_file_prefix 的字典值，可为空）
     * @param bizType 业务类型（字典 eval_file_biz_type 的字典值，必填）
     * @param bizId 业务对象ID（可空；为空时不做幂等复用，当前版本无回填机制，为空即保持为空）
     * @return 附件台账记录
     */
    BizFile uploadFile(MultipartFile file, String bizPrefix, String bizType, Long bizId);

    /**
     * 按ID查询有效附件（不含已删除）
     *
     * @param fileId 附件ID
     * @return 附件记录，不存在返回 null
     */
    BizFile selectBizFileById(Long fileId);

    /**
     * 条件查询附件列表（del_flag=0）
     *
     * @param query 查询条件（bizType/bizId/fileName/bizPrefix）
     * @return 附件列表
     */
    List<BizFile> selectBizFileList(BizFile query);

    /**
     * 按提报册聚合佐证附件（评审端「佐证附件汇总」用，只读）
     *
     * <p>与 {@link #selectBizFileList} 的差别只在<b>口径</b>：那个按单一 {@code biz_id}
     * 精确查，而产业图佐证的 {@code biz_id} 是证据行ID、不是册子ID，单查永远查不到。
     * 本方法按册子把三类佐证聚合齐：产业图佐证经证据行的 {@code file_id} 回查，
     * 能力表 / 岗位图佐证按册子ID ── 理由与边界见
     * {@code BizFileMapper#selectEvidenceFilesBySubmission}。
     *
     * @param submissionId 册子ID
     * @return 附件列表（仅 {@code del_flag='0'}），无附件时为空列表
     */
    List<BizFile> selectEvidenceFilesBySubmission(Long submissionId);

    /**
     * 逻辑删除附件；附件所属提报册已定格（快照）的拒绝删除
     *
     * <p>禁删判定不看 {@code snap_flag}（该列无写入点），
     * 而是按 {@code biz_id = eval_submission.submission_id} 反查册子真实状态，
     * 见 {@code BizFileServiceImpl#isSnapshotLocked}。
     *
     * @param fileId 附件ID
     * @return 影响行数
     */
    int deleteBizFileById(Long fileId);

    /**
     * 解析附件在磁盘上的绝对路径
     *
     * @param bizFile 附件记录
     * @return 绝对路径
     */
    String resolveAbsolutePath(BizFile bizFile);

    /**
     * 批量补展示名称与禁删标记
     *
     * <p>两件事：① {@code uploaderUserId} → {@code uploaderName}；
     * ② 按册子真实定格状态重算 {@code snapFlag} 并下发（库内该列无写入点，
     * 直接下发会让前端的删除按钮永远可点）。
     *
     * <p>调用方在转 VO 后调用；整页各一次批量查询，与行数无关。
     *
     * @param rows 附件行数据（可为 null 或空，此时不做任何事）
     */
    void fillDisplayNames(List<BizFileVo> rows);
}
