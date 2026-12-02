package com.ruoyi.sztb.support.service.impl;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.ruoyi.sztb.support.mapper.OrgNameMapper;
import com.ruoyi.sztb.support.service.IOrgNameService;

/**
 * 组织与批次名称查询服务实现（模块 08）
 *
 * <p>纯只读，不开事务：单表 IN 查询，失败也不改变任何状态。
 *
 * @author yly
 */
@Service
public class OrgNameServiceImpl implements IOrgNameService
{
    @Autowired
    private OrgNameMapper orgNameMapper;

    @Override
    public Map<Long, String> majorNames(Collection<Long> majorIds)
    {
        if (isEmpty(majorIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectMajorNames(majorIds));
    }

    @Override
    public Map<Long, String> collegeNames(Collection<Long> collegeIds)
    {
        if (isEmpty(collegeIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectCollegeNames(collegeIds));
    }

    @Override
    public Map<Long, String> batchNames(Collection<Long> batchIds)
    {
        if (isEmpty(batchIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectBatchNames(batchIds));
    }

    @Override
    public Map<Long, String> expertNames(Collection<Long> expertIds)
    {
        if (isEmpty(expertIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectExpertNames(expertIds));
    }

    @Override
    public Map<Long, String> expertCodes(Collection<Long> expertIds)
    {
        if (isEmpty(expertIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectExpertCodes(expertIds));
    }

    @Override
    public Map<Long, String> yearNames(Collection<Long> yearIds)
    {
        if (isEmpty(yearIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectYearNames(yearIds));
    }

    @Override
    public Map<Long, String> enterpriseNames(Collection<Long> entIds)
    {
        if (isEmpty(entIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectEnterpriseNames(entIds));
    }

    @Override
    public Map<Long, String> userNames(Collection<Long> userIds)
    {
        if (isEmpty(userIds))
        {
            return Collections.emptyMap();
        }
        return toNameMap(orgNameMapper.selectUserNames(userIds));
    }

    @Override
    public Long collegeIdOfMajor(Long majorId)
    {
        return majorId == null ? null : orgNameMapper.selectCollegeIdByMajorId(majorId);
    }

    @Override
    public Long majorIdOfUser(Long userId)
    {
        return userId == null ? null : orgNameMapper.selectMajorIdByUserId(userId);
    }

    @Override
    public Long collegeIdOfUser(Long userId)
    {
        return userId == null ? null : orgNameMapper.selectCollegeIdByUserId(userId);
    }

    @Override
    public List<Long> majorIdsOfCollege(Long collegeId)
    {
        return collegeId == null ? Collections.emptyList() : orgNameMapper.selectMajorIdsByCollegeId(collegeId);
    }

    /** 空集合必须先拦掉：直接拼 IN () 是 SQL 语法错误 */
    private boolean isEmpty(Collection<Long> ids)
    {
        return ids == null || ids.isEmpty();
    }

    /** 行集合 → ID 名称映射（跳过 id 非数字或名称为空的行） */
    private Map<Long, String> toNameMap(List<Map<String, Object>> rows)
    {
        if (rows == null || rows.isEmpty())
        {
            return Collections.emptyMap();
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows)
        {
            Object id = row.get("id");
            Object name = row.get("name");
            if (id instanceof Number && name != null)
            {
                result.put(((Number) id).longValue(), name.toString());
            }
        }
        return result;
    }
}
