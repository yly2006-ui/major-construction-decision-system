package com.ruoyi.sztb.output.service;

import com.ruoyi.sztb.output.domain.dto.OutThreeListItemUpdate;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;
import com.ruoyi.sztb.output.domain.vo.OutThreeListItemVo;
import com.ruoyi.sztb.output.domain.vo.OutThreeListVo;
import java.util.List;
import java.util.Map;

/**
 * 三张清单服务（模块 07）
 *
 * <p>清单生成 → 锁定 → 报送导出登记。
 *
 * <p>审定完成后生成「重点强化 / 升级培育 / 限制撤销」三张清单，
 * 教务处点确定后清单锁定、其他角色不可改。
 * <p>「解锁申请 → 二级审批」流程未实现，{@code out_list_unlock_log} 表已建好但无调用方。
 *
 * @author yly
 */
public interface IOutThreeListService
{

    /**
     * 查询清单列表（批次/学年/类型/状态精确）
     *
     * @param query
     * @return 结果
     */
    List<OutThreeList> selectList(OutThreeList query);

    /**
     * 按清单ID查询
     *
     * @param listId
     * @return 结果
     */
    OutThreeList selectById(Long listId);

    /**
     * 清单详情（含条目列表、缺项清单、是否可锁定）
     *
     * <p>返回的 {@code missingFields} 与 {@code canLock} 供前端在锁定前提示，
     * 与 {@link #lock(Long)} 使用同一套必填口径。
     *
     * @param listId
     * @return 结果
     */
    Map<String, Object> selectDetail(Long listId);

    /**
     * 按批次生成三张清单（取已审定结论；已生成则报错，不覆盖）
     *
     * <p>生成时按产业图带出建设/升级方向初稿，按结论类别带出拟支持措施；
     * 处置方式必须人工选择，暂停年份在选定处置方式后自动带出。
     *
     * @param batchId
     * @return 结果
     */
    List<OutThreeList> generate(Long batchId);

    /**
     * 修改清单条目（锁定前补录/修正）
     *
     * <p>方向、支持措施为生成初稿，教务处可在锁定前修正；处置方式必须人工选择，
     * 选「暂停招生」且年份为空时自动按学年带出。清单锁定后条目不可再改。
     *
     * @param listId 清单ID
     * @param itemId 条目ID
     * @param update 补录内容（null 字段不改，空串清空）
     * @return 影响条数
     */
    int updateItem(Long listId, Long itemId, OutThreeListItemUpdate update);

    /**
     * 锁定清单：先校验必填字段齐全，再写锁定时间/人/版本号/水印，之后条目不可改
     *
     * @param listId
     * @return 影响条数
     */
    int lock(Long listId);

    /**
     * 登记报送导出文件（记录 fileId；后端直出 Excel 的场景见 {@link #exportExcel}）
     *
     * @param listId
     * @param fileId
     * @return 影响条数
     */
    int markExported(Long listId, Long fileId);

    /**
     * 生成清单报送 Excel（**后端直出**，带版本号与水印）
     *
     * <p>依据「导出 Excel/PDF」+「报送版本带水印与版本号」。
     * 水印与版本号取自清单头（{@code watermark_text} / {@code list_version}），
     * **不由前端拼**——报送件是给党委会看的，标识必须来自库、不可被绕过。
     *
     * <p>任何状态都可导出（草稿态导出的是「待审议版」），但**同时写一条审计留痕**，
     * 记下谁在何时导出了哪个版本。
     *
     * @param listId 清单ID
     * @return xlsx 字节内容
     */
    byte[] exportExcel(Long listId);

    /**
     * 为清单主体响应补齐展示用名称（批次 / 学年）
     *
     * <p>B 线业务表只存外键 ID，名称在 A 线 {@code eval_batch} / {@code eval_school_year}。
     * 本方法把本页所有 ID 去重后一次性取回名称再原地回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * <p>方法名不叫 {@code fillDisplayNames}：清单主体与清单条目两个方法在泛型擦除后
     * 签名同为 {@code fillDisplayNames(List)}，同名会编译失败。
     *
     * @param rows 已由 Convert 转换完成的清单响应列表（原地回填，不返回新集合）
     */
    void fillListDisplayNames(List<OutThreeListVo> rows);

    /**
     * 为清单条目响应补齐展示用名称（专业 / 学院）
     *
     * <p>B 线业务表只存外键 ID，名称在 A 线 {@code org_major} / {@code org_college}。
     * 本方法把本页所有 ID 去重后一次性取回名称再原地回填，<b>不是逐行查库</b>。
     * 单条详情同样走本方法（传单元素列表）。
     *
     * <p>方法名不叫 {@code fillDisplayNames}：理由同 {@link #fillListDisplayNames}。
     *
     * @param rows 已由 Convert 转换完成的清单条目响应列表（原地回填，不返回新集合）
     */
    void fillItemDisplayNames(List<OutThreeListItemVo> rows);
}
