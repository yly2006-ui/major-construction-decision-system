package com.ruoyi.sztb.org.service;

import com.ruoyi.common.core.domain.R;
import com.ruoyi.common.core.page.TableDataInfo;
import com.ruoyi.sztb.org.domain.create.DimAnchorScaleCreate;
import com.ruoyi.sztb.org.domain.query.DimAnchorScaleQuery;
import com.ruoyi.sztb.org.domain.update.DimAnchorScaleUpdate;
import com.ruoyi.sztb.org.domain.vo.DimAnchorScaleVo;

/**
 * 锚点评级量表服务（模块 01，T01-7、BR-DICT-05）
 *
 * 版本化约定：新增档位 = 新版本行，不改旧行（历史评分引旧版本）。
 * 因此条目内容不支持修改，仅允许停用（status 1）；不提供删除。
 *
 * 事务约定：create / updateAnchorScale 为事务方法，并写审计日志
 * （IBizAuditService 以 MANDATORY 传播，必须依附调用方事务）。
 *
 * @author ocy
 */
public interface IDimAnchorScaleService {

    /**
     * 查询量表条目列表
     *
     * 分页由调用方控制：须先 PageHelper.startPage 再调用本方法——PageHelper 依赖 ThreadLocal，
     * 两次调用之间不得插入其它查询。调用方未分页时返回全量数据，total 即数据条数。
     *
     * 返回值已装配为表格响应体（rows + total + code/msg），调用方直接返回即可。
     * total 在 MapStruct 转换前从 Page 取出，转换产生的新 List 不再携带分页信息。
     *
     * @param query 查询条件（scaleVersion/dimCode/anchorLevel/status，均为可选精确匹配）
     * @return 当前页数据与总数
     */
    TableDataInfo<DimAnchorScaleVo> pageQuery(DimAnchorScaleQuery query);

    /**
     * 按ID查询量表条目详情
     *
     * @param scaleId 量表条目ID
     * @return 量表条目视图对象
     */
    R<DimAnchorScaleVo> detail(Long scaleId);

    /**
     * 新增量表条目
     *
     * 「版本+维度+档位」三元组唯一；新增条目应使用新版本号（T01-7，不改旧行）。
     *
     * @param create 量表条目新增参数
     * @return 操作结果
     */
    R<?> create(DimAnchorScaleCreate create);

    /**
     * 停用/启用量表条目（版本化数据，内容不可修改，仅可变更 status）
     *
     * @param update 量表条目更新参数（仅 scaleId + status）
     * @return 操作结果
     */
    R<?> updateAnchorScale(DimAnchorScaleUpdate update);
}
