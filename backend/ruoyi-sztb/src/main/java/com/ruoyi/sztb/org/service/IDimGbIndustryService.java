package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimGbIndustryCreate;
import com.ruoyi.sztb.org.domain.query.DimGbIndustryQuery;
import com.ruoyi.sztb.org.domain.update.DimGbIndustryUpdate;
import com.ruoyi.sztb.org.domain.vo.DimGbIndustryVo;

/**
 * 国标行业分类服务（模块 01，BR-DICT-04）
 *
 * 入参约束：列表收 Query、新增收 Create、修改收 Update；出参统一 Vo。
 * 分层约定：controller 只做参数绑定与分页，实体的组装与校验都在本层完成。
 *
 * 事务约定：create / updateGbIndustry / deleteGbIndustry 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimGbIndustryService {

    /**
     * 查询行业分类列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（gbCode/gbName 模糊，gbLevel/parentId/status 精确）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimGbIndustryVo> pageQuery(DimGbIndustryQuery query);

    /**
     * 按ID查询行业分类详情
     *
     * @param gbId 行业分类ID
     * @return 行业分类视图对象
     */
    R<DimGbIndustryVo> detail(Long gbId);

    /**
     * 新增行业分类
     *
     * 行业代码全局唯一（uk_gb_code）；层级须在字典 eval_gb_level 内；status 不传默认 0正常。
     *
     * @param create 行业分类新增参数
     * @return 操作结果
     */
    R<?> create(DimGbIndustryCreate create);

    /**
     * 修改行业分类
     *
     * 行业代码不允许修改（对外标识）；仅更新传入的字段，未传字段保持原值。
     *
     * @param update 行业分类更新参数
     * @return 操作结果
     */
    R<?> updateGbIndustry(DimGbIndustryUpdate update);

    /**
     * 删除行业分类（逻辑删除，del_flag=2）
     *
     * 删除为逻辑删除；有下级大类、被产业链或样本企业引用时不允许删除。
     * 删除后行业代码不可复用（uk_gb_code 不区分 del_flag，查重含已删除行）。
     *
     * @param gbId 行业分类ID
     * @return 操作结果
     */
    R<?> deleteGbIndustry(Long gbId);
}
