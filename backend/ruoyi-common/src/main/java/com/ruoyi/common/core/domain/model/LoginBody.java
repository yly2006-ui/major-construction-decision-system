package com.ruoyi.common.core.domain.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 用户登录对象
 *
 * @author ruoyi
 */
@Schema(description = "用户登录请求体")
public class LoginBody
{
    /**
     * 用户名
     */
    @Schema(description = "用户账号", example = "admin")
    private String username;

    /**
     * 用户密码
     */
    @Schema(description = "用户密码", example = "admin123")
    private String password;

    /**
     * 验证码
     */
    @Schema(description = "图形验证码", hidden = true)
    private String code;

    /**
     * 唯一标识
     */
    @Schema(description = "验证码唯一标识", hidden = true)
    private String uuid;

    public String getUsername()
    {
        return username;
    }

    public void setUsername(String username)
    {
        this.username = username;
    }

    public String getPassword()
    {
        return password;
    }

    public void setPassword(String password)
    {
        this.password = password;
    }

    public String getCode()
    {
        return code;
    }

    public void setCode(String code)
    {
        this.code = code;
    }

    public String getUuid()
    {
        return uuid;
    }

    public void setUuid(String uuid)
    {
        this.uuid = uuid;
    }
}
