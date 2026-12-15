package cn.campus.core.common;

public record Result<T>(int errno, String errmsg, T data) {
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "成功", data);
    }

    public static Result<Void> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}
