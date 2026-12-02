package com.ruoyi.sztb.output.mapper;

import java.util.List;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.output.domain.entity.DecisionOrder;
import com.ruoyi.sztb.output.domain.vo.DecisionOrderOptionVo;

/**
 * 决策单 Mapper（模块 07）
 *
 * @author yly
 */
public interface DecisionOrderMapper extends BaseMapper<DecisionOrder>
{
    /**
     * 条件闭环：仅当决策单仍处于「预期状态」时才置为 closed（并发幂等）
     *
     * 用于 close：先读状态做业务校验，再用本方法抢占流转。
     * 影响行数为 0 说明状态已被他人变更（双击 / 并行提交），调用方应报错让用户刷新，
     * 避免出现「同一决策单两条闭环留痕」且后写覆盖前写。
     *
     * @param orderId 决策单ID
     * @param expectStatus 预期当前状态（校验时读到的那个）
     * @return 影响行数（1=抢占成功，0=已被他人处理）
     */
    @Update("update decision_order set order_status = 'closed', update_time = now() "
            + "where order_id = #{orderId} and order_status = #{expectStatus}")
    int closeIfMatch(@Param("orderId") Long orderId,
                     @Param("expectStatus") String expectStatus);

    /**
     * 条件调整结论类别：仅当决策单仍处于「读到的原类别」时才写入（并发幂等）
     *
     * 用于 adjust：先读类别做业务校验，再用本方法抢占。影响行数为 0 说明已被他人调整，
     * 调用方应报错让用户刷新，避免同一结论留下两条 ORDER_ADJUST 留痕（后写覆盖前写）。
     *
     * @param orderId 决策单ID
     * @param category 新类别
     * @param resourcePolicy 新资源政策提示（随类别联动）
     * @param adjustReason 调整理由
     * @param expectCategory 预期原类别（校验时读到的那个）
     * @return 影响行数（1=抢占成功，0=已被他人调整）
     */
    @Update("update decision_order set category = #{category}, resource_policy = #{resourcePolicy}, "
            + "adjust_flag = '1', adjust_reason = #{adjustReason}, update_time = now() "
            + "where order_id = #{orderId} and category = #{expectCategory}")
    int adjustIfMatch(@Param("orderId") Long orderId,
                      @Param("category") String category,
                      @Param("resourcePolicy") String resourcePolicy,
                      @Param("adjustReason") String adjustReason,
                      @Param("expectCategory") String expectCategory);

    /**
     * 查询决策单「决策单ID」下拉候选（新增行动任务表单用）
     *
     * <p>只出键值 + 状态，<b>名称一律由 Service 用 {@code IOrgNameService} 批量回填</b>，不做 JOIN ——
     * 与本模块其余查询、以及 {@code DecisionTaskServiceImpl#fillDisplayNames} 的口径一致
     * （名称在 A 线 {@code org_major} / {@code org_college} / {@code eval_batch} / {@code eval_school_year}，
     * 跨线只读纪律下统一走 OrgNameMapper）。
     *
     * <p>{@code excludeClosed} 由调用方翻译成「是否包含已闭环」：已闭环的决策单不再作为执行中的单子跟踪，
     * 往里挂新任务只会挂出孤儿行，故默认滤掉。台账筛选栏要看历史闭环单时，传 includeClosed=true 即可全量。
     *
     * <p>{@code limit} 是取数上界（调用方传 Service 的常量）：候选 = 专业数 × 学年度数，
     * 全校量级下也就几十到几百行，但仍留个上界防止脏数据把下拉撑爆。
     *
     * <p>列别名逐个写死：本库 mybatis-config.xml 的 mapUnderscoreToCamelCase 是注释掉的（默认 false），
     * 不写别名就全字段为 null。
     *
     * <p>SQL 用 {@code !=} 而非 {@code <>}：注解里的 {@code <script>} 会被当作 XML 解析，
     * 尖括号必须转义，直接用 {@code !=} 省掉这层转义、也不会写漏。
     *
     * @param majorId       专业ID，null 表示不过滤
     * @param collegeId     学院ID，null 表示不过滤
     * @param excludeClosed 是否滤掉已闭环（closed）的决策单
     * @param limit         取数上界
     * @return 候选行（按 major_id、order_id 倒序）
     */
    @Select("<script>"
            + "select o.order_id as orderId, o.order_code as orderCode, o.batch_id as batchId, "
            + "o.year_id as yearId, o.major_id as majorId, o.college_id as collegeId, "
            + "o.category as category, o.order_status as orderStatus "
            + "from decision_order o "
            + "where 1 = 1 "
            + "<if test='excludeClosed'>and o.order_status != 'closed' </if>"
            + "<if test='majorId != null'>and o.major_id = #{majorId} </if>"
            + "<if test='collegeId != null'>and o.college_id = #{collegeId} </if>"
            + "order by o.major_id, o.order_id desc "
            + "limit #{limit}"
            + "</script>")
    List<DecisionOrderOptionVo> selectOrderOptions(@Param("majorId") Long majorId,
                                                   @Param("collegeId") Long collegeId,
                                                   @Param("excludeClosed") boolean excludeClosed,
                                                   @Param("limit") int limit);
}
