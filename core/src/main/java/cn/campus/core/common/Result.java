package cn.campus.core.common;

/**
 * 统一响应体
 * @author Qi Shao
 * @date created in 2026/12/14
 */
public record Result<T>(int errno, String errmsg, T data) {
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "成功", data);
    }

    public static Result<Void> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
