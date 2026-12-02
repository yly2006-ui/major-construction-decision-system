package com.ruoyi.framework.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.ruoyi.common.utils.SecurityUtils;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * MyBatis-Plus 审计字段自动填充器
 *
 * 配合 ruoyi-common 的 BaseEntity 使用，自动维护四个审计字段：
 * 插入时填充 createBy / createTime / updateBy / updateTime；
 * 更新时填充 updateBy / updateTime。
 *
 * 说明：
 * 1. 采用 strict 模式填充，仅当字段存在且当前值为 null 时生效，
 *    与若依原有的手动 setCreateBy 写法共存不冲突；
 * 2. 无登录上下文（定时任务、系统内部调用）时兜底 "system"，不抛异常。
 *
 * @author yly
 */
@Component
public class SztbMetaObjectHandler implements MetaObjectHandler
{
    /** 无登录上下文时的兜底操作人 */
    private static final String SYSTEM_OPERATOR = "system";

    @Override
    public void insertFill(MetaObject metaObject)
    {
        Date now = new Date();
        String operator = currentUsername();
        this.strictInsertFill(metaObject, "createBy", String.class, operator);
        this.strictInsertFill(metaObject, "createTime", Date.class, now);
        this.strictInsertFill(metaObject, "updateBy", String.class, operator);
        this.strictInsertFill(metaObject, "updateTime", Date.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject)
    {
        this.strictUpdateFill(metaObject, "updateBy", String.class, currentUsername());
        this.strictUpdateFill(metaObject, "updateTime", Date.class, new Date());
    }

    /**
     * 获取当前登录用户名；无登录上下文时兜底返回 "system"
     *
     * @return 当前登录用户名 / system
     */
    private String currentUsername()
    {
        try
        {
            return SecurityUtils.getUsername();
        }
        catch (Exception e)
        {
            return SYSTEM_OPERATOR;
        }
    }
}
