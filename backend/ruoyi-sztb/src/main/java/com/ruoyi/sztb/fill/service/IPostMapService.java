package com.ruoyi.sztb.fill.service;

import java.util.List;
import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.fill.domain.create.PostEnterpriseBatchCreate;
import com.ruoyi.sztb.fill.domain.create.PostMapCreate;
import com.ruoyi.sztb.fill.domain.query.PostEnterpriseQuery;
import com.ruoyi.sztb.fill.domain.query.PostMapQuery;
import com.ruoyi.sztb.fill.domain.update.PostMapUpdate;
import com.ruoyi.sztb.fill.domain.vo.PostEnterpriseVo;
import com.ruoyi.sztb.fill.domain.vo.PostMapVo;

/**
 * 岗位图服务（模块 04 / T04-3）
 *
 * <p>管两条：核心岗位清单与每岗的样本企业（≥3 家达标，不足只黄标不阻断，BR-FILL-03）。
 *
 * <p><b>样本企业不提供编辑接口</b>：一行只有「企业 + 佐证」两个可变内容，
 * 改就是删了重挂，多一个 edit 只会让调用方在「改 ent_id 还是改 file_id」上纠结。
 * 前端用 {@link #replaceSamples} 做整体替换即可。
 *
 * <p><b>所有写方法第一行都是编辑守卫</b>：册子提交后内容锁定。
 *
 * @author ocy
 */
public interface IPostMapService
{
    /**
     * 查询岗位清单
     *
     * @param query 查询条件
     * @return 分页列表（含样本企业与来源标签列表）
     */
    TableDataInfo<PostMapVo> pageQuery(PostMapQuery query);

    /**
     * 岗位详情
     *
     * @param postId 岗位行ID
     * @return 岗位（含样本企业）
     */
    R<PostMapVo> detail(Long postId);

    /**
     * 新增岗位
     *
     * <p>校验：同一册子内岗位名不能重复、所属链必须是<b>本册子已挂接的链</b>、
     * 环节必须属于该链、学历需求与数据来源须命中字典。
     *
     * @param create 新增入参
     * @return 操作结果
     */
    R<?> create(PostMapCreate create);

    /**
     * 修改岗位
     *
     * @param update 修改入参
     * @return 操作结果
     */
    R<?> updatePost(PostMapUpdate update);

    /**
     * 删除岗位（连带删除样本企业与三级映射）
     *
     * @param postIds 岗位行ID集合
     * @return 操作结果
     */
    R<?> remove(List<Long> postIds);

    /**
     * 查询某岗位的样本企业
     *
     * @param query 查询条件
     * @return 分页列表
     */
    TableDataInfo<PostEnterpriseVo> pageSample(PostEnterpriseQuery query);

    /**
     * 整体替换某岗位的样本企业
     *
     * <p>先清空再按传入顺序重挂，语义是「这就是该岗位当前的样本企业全集」。
     * 比逐个增删更贴合前端「多选企业后一次保存」的交互，也天然处理了取消勾选。
     *
     * @param batch 岗位ID + 企业ID列表（可为空列表表示清空）
     * @return 操作结果
     */
    R<?> replaceSamples(PostEnterpriseBatchCreate batch);

    /**
     * 删除样本企业
     *
     * @param ids 样本行ID集合
     * @return 操作结果
     */
    R<?> removeSample(List<Long> ids);
}
