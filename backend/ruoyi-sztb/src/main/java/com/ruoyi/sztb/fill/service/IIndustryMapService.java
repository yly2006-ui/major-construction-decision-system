package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.fill.domain.create.IndustryEvidenceCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryMapCreate;
import com.ruoyi.sztb.fill.domain.create.IndustryMapSyncSave;
import com.ruoyi.sztb.fill.domain.query.IndustryEvidenceQuery;
import com.ruoyi.sztb.fill.domain.query.IndustryMapQuery;
import com.ruoyi.sztb.fill.domain.update.IndustryEvidenceUpdate;
import com.ruoyi.sztb.fill.domain.update.IndustryMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.ChainLinkOptionVo;
import com.ruoyi.sztb.fill.domain.vo.ChainOptionVo;
import com.ruoyi.sztb.fill.domain.vo.EnterpriseOptionVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryEvidenceVo;
import com.ruoyi.sztb.fill.domain.vo.IndustryMapVo;

/**
 * 产业图服务（模块 04 / T04-2）
 *
 * <p>管两条：挂接链本身（≥2 条且不设上限，2026-10-12 起）与链上的证据企业（≥3 家且含龙头/配套 ≥1，BR-FILL-02）。
 *
 * <p><b>证据企业不单独建一套 Controller/Service</b>：证据行的增删必然要回填父链的
 * {@code evidence_count / evidence_ok_flag}，拆成两个事务反而制造不一致窗口。
 * 所以证据企业作为本服务的子资源，方法与主资源同处一个服务、共用一个事务边界。
 *
 * <p><b>所有写方法第一行都是编辑守卫</b>（{@code submissionService.editableError}）：
 * 册子一旦提交就锁定，改内容必须先走退回或解锁。
 *
 * @author ocy
 */
public interface IIndustryMapService
{
    /**
     * 查询产业图挂接行
     *
     * @param query 查询条件
     * @return 分页列表
     */
    TableDataInfo<IndustryMapVo> pageQuery(IndustryMapQuery query);

    /**
     * 产业图详情
     *
     * @param mapId 挂接行ID
     * @return 挂接行（含证据企业）
     */
    R<IndustryMapVo> detail(Long mapId);

    /**
     * 新增挂接链
     *
     * <p>校验：链必须存在且生效、切入环节必须属于该链、六分类与信息来源必须命中字典、
     * 趋势研判 ≤500 字、同一条链不能重复挂。<b>条数不设上限</b>（2026-10-12 起），
     * 下限「至少 2 条」在提交时由提交校验判，新增这一刻不拦。
     *
     * @param create 新增入参
     * @return 操作结果
     */
    R<?> create(IndustryMapCreate create);

    /**
     * 修改挂接链
     *
     * <p>不允许换链——换链等于删一条再建一条，会连带使已挂的证据企业与岗位失效。
     *
     * @param update 修改入参
     * @return 操作结果
     */
    R<?> updateMap(IndustryMapUpdate update);

    /**
     * 同步保存：挂接行 + 链上证据企业一次落库
     *
     * <p>补的是「证据表 {@code map_id} NOT NULL、而新增挂接行又不返回主键」这个结构性缺口：
     * 服务端在同一事务里先落挂接行拿 ID，再按差集同步证据企业，
     * 失败整笔回滚，不留「有链无证据」的半截数据。
     *
     * <p>证据集合是<b>整体声明</b>语义：{@code null} 不动证据、空列表清空、
     * 有值则以它为准（交集保留、新增插入、缺失删除）。
     *
     * @param save 同步保存入参（mapId 为空=新增，有值=修改）
     * @return 保存后的挂接行（含证据明细与回填后的达标标记）
     */
    R<IndustryMapVo> syncSave(IndustryMapSyncSave save);

    /**
     * 删除挂接链（连带删除链上证据企业；<b>若链下已挂岗位则拒绝删除</b>）
     *
     * <p>级联只覆盖证据企业：那张表没有 {@code submission_id}，父行一删就再也找不回它，
     * 只能跟着删。但岗位不级联——岗位上还挂着样本企业与三级映射，
     * 静默连带删掉的代价远大于让用户多点一次「先移除岗位」。因此链下还有岗位时直接拒绝，
     * 并回显具体数量。
     *
     * @param mapIds 挂接行ID集合
     * @return 操作结果
     */
    R<?> remove(List<Long> mapIds);

    /**
     * 查询链上证据企业
     *
     * @param query 查询条件
     * @return 分页列表
     */
    TableDataInfo<IndustryEvidenceVo> pageEvidence(IndustryEvidenceQuery query);

    /**
     * 新增链上证据企业
     *
     * <p>校验：企业必须存在、<b>必须已挂在本链上</b>（dim_enterprise_chain，本链企业池够大时才判）、
     * 同一链下不能重复挂同一家、企业角色须命中字典。
     * 落库后回填父链的证据统计。
     *
     * @param create 新增入参
     * @return 操作结果
     */
    R<?> createEvidence(IndustryEvidenceCreate create);

    /**
     * 修改链上证据企业（只改角色与佐证，企业与所属链不可换）
     *
     * @param update 修改入参
     * @return 操作结果
     */
    R<?> updateEvidence(IndustryEvidenceUpdate update);

    /**
     * 批量新增链上证据企业
     *
     * @param creates 新增入参集合
     * @return 操作结果
     */
    R<?> createEvidenceBatch(List<IndustryEvidenceCreate> creates);

    /**
     * 删除链上证据企业
     *
     * @param evidenceIds 证据行ID集合
     * @return 操作结果
     */
    R<?> removeEvidence(List<Long> evidenceIds);

    /**
     * 产业链下拉选项（产业图与岗位图共用）
     *
     * @return 生效中的产业链
     */
    R<List<ChainOptionVo>> chainOptions();

    /**
     * 环节下拉选项（按链过滤）
     *
     * @param chainId 产业链ID
     * @return 该链下的受控环节，按 link_order 升序
     */
    R<List<ChainLinkOptionVo>> linkOptions(Long chainId);

    /**
     * 企业下拉选项（按链过滤，只出挂在该链上的企业）
     *
     * @param chainId 产业链ID，可空（空则返回全部）
     * @return 企业选项
     */
    R<List<EnterpriseOptionVo>> enterpriseOptions(Long chainId);
}
