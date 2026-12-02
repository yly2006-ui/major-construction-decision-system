package com.ruoyi.sztb.org.mapper;

import org.apache.ibatis.annotations.Param;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.ruoyi.sztb.org.domain.entity.OrgMajor;
import org.springframework.stereotype.Repository;

/**
 * 专业档案 Mapper
 *
 * 说明：删除守卫查询查 eval_batch_major（A 线表）——专业已进入批次参评范围后不允许删除。
 *
 * 自定义 SQL 见 resources/mapper/org/OrgMajorMapper.xml。
 *
 * @author ocy
 */
@Repository
public interface OrgMajorMapper extends BaseMapper<OrgMajor>
{
    /**
     * 统计指定专业编码是否已存在（含已逻辑删除的，因为唯一键不区分 del_flag）
     *
     * @param majorCode 国家专业目录编码
     * @return 条数
     */
    long countByCode(@Param("majorCode") String majorCode);

    /**
     * 统计该专业被多少个批次纳入参评范围（删除守卫）
     *
     * @param majorId 专业ID
     * @return 条数
     */
    long countBatchMajor(@Param("majorId") Long majorId);
}
