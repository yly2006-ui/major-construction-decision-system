package com.ruoyi.sztb.output.mapper;

import java.util.Date;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.output.domain.entity.OutThreeList;

/**
 * 三张清单 Mapper（模块 07）
 *
 * @author yly
 */
public interface OutThreeListMapper extends BaseMapper<OutThreeList>
{
    /**
     * 条件锁定：仅当清单当前**不是「已锁定」**时才执行锁定（并发幂等）
     *
     * 锁定人 / 锁定时间与状态在同一条 UPDATE 里写入，保证三个字段同源，
     * 不会出现「两个锁定人、两条 locked_at」的并发双写。
     *
     * @param listId 清单ID
     * @param lockedBy 锁定人用户ID
     * @param lockedAt 锁定时间
     * @return 影响行数（1=锁定成功，0=已被他人处理）
     */
    @Update("update out_three_list set list_status = 'locked', locked_at = #{lockedAt}, locked_by = #{lockedBy} "
            + "where list_id = #{listId} and list_status <> 'locked'")
    int lockIfUnlocked(@Param("listId") Long listId,
                       @Param("lockedBy") Long lockedBy,
                       @Param("lockedAt") Date lockedAt);
}
