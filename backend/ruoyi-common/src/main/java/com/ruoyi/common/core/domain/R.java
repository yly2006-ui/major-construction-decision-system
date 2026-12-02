package com.ruoyi.common.core.domain;

import java.io.Serializable;
import com.ruoyi.common.constant.HttpStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Getter;
import lombok.Setter;

/**
 * 统一响应信息主体
 *
 * <p>全站接口统一返回本类型：业务数据放进 {@code data}，列表分页数据放进
 * {@code data} 的 {@link com.ruoyi.common.core.page.PageResult}。
 *
 * @author ruoyi
 */
@Schema(description = "统一响应信息主体")
@Getter
@Setter
public class R<T> implements Serializable
{
    private static final long serialVersionUID = 1L;

    /** 成功 */
    public static final int SUCCESS = HttpStatus.SUCCESS;

    /** 失败 */
    public static final int FAIL = HttpStatus.ERROR;

    /** 状态码：200 成功，其余为失败 */
    @Schema(description = "状态码：200 成功，其余为失败", example = "200")
    private int code;

    /** 提示信息 */
    @Schema(description = "提示信息", example = "操作成功")
    private String msg;

    /** 响应数据 */
    @Schema(description = "响应数据，可能为对象、数组或分页结果")
    private T data;

    public static <T> R<T> ok()
    {
        return restResult(null, SUCCESS, "操作成功");
    }

    public static <T> R<T> ok(T data)
    {
        return restResult(data, SUCCESS, "操作成功");
    }

    public static <T> R<T> ok(T data, String msg)
    {
        return restResult(data, SUCCESS, msg);
    }

    public static <T> R<T> fail()
    {
        return restResult(null, FAIL, "操作失败");
    }

    public static <T> R<T> fail(String msg)
    {
        return restResult(null, FAIL, msg);
    }

    public static <T> R<T> fail(T data)
    {
        return restResult(data, FAIL, "操作失败");
    }

    public static <T> R<T> fail(T data, String msg)
    {
        return restResult(data, FAIL, msg);
    }

    public static <T> R<T> fail(int code, String msg)
    {
        return restResult(null, code, msg);
    }

    /**
     * 按写库结果返回：成功带上数据与「xx成功」，失败返回「xx失败」
     *
     * @param b 写库是否成功
     * @param data 成功时返回的数据，可为 null
     * @param str 动作名，如「新建」
     * @return 响应信息主体
     */
    public static <T> R<T> to(boolean b, T data, String str)
    {
        if (b)
        {
            return R.ok(data, str + "成功");
        }
        return R.fail(str + "失败");
    }

    /**
     * 按影响行数返回：大于 0 为成功
     *
     * @param rows 影响行数
     * @return 响应信息主体
     */
    public static <T> R<T> toR(Integer rows)
    {
        return rows != null && rows > 0 ? ok() : fail();
    }

    /**
     * 按影响行数返回：大于 0 为成功
     *
     * @param rows 影响行数
     * @return 响应信息主体
     */
    public static <T> R<T> toR(Long rows)
    {
        return rows != null && rows > 0 ? ok() : fail();
    }

    /**
     * 按布尔结果返回
     *
     * @param b 是否成功
     * @return 响应信息主体
     */
    public static <T> R<T> toR(Boolean b)
    {
        return Boolean.TRUE.equals(b) ? ok() : fail();
    }

    private static <T> R<T> restResult(T data, int code, String msg)
    {
        R<T> apiResult = new R<>();
        apiResult.setCode(code);
        apiResult.setData(data);
        apiResult.setMsg(msg);
        return apiResult;
    }

    public static <T> Boolean isError(R<T> ret)
    {
        return !isSuccess(ret);
    }

    public static <T> Boolean isSuccess(R<T> ret)
    {
        return R.SUCCESS == ret.getCode();
    }
}