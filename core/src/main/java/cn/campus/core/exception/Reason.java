package cn.campus.core.exception;

public enum Reason {
    UNAUTHENTICATED(40001, 401, "请重新登录"),
    FORBIDDEN(40003, 403, "无权执行此操作"),
    NOT_FOUND(40004, 404, "资源不存在"),
    INVALID_PARAMETER(40000, 400, "参数错误"),
    USER_NOT_FOUND(42001, 404, "用户不存在"),
    SEAT_NOT_FOUND(43001, 404, "座位不存在"),
    SEAT_DISABLED(43002, 409, "座位已停用"),
    SEAT_CLOSED(43003, 403, "不在自习室开放时间"),
    INTERNAL_ERROR(50000, 500, "服务暂时不可用"),
    INVALID_SLOT(41001, 400, "请选择七天内尚未结束的整点时段"),
    CHECK_IN_CLOSED(41002, 409, "当前状态或时间不允许签到"),
    CANNOT_CANCEL(41003, 409, "预约不能取消"),
    BLACKLISTED(41004, 403, "账号已列入黑名单"),
    SLOT_TAKEN(41005, 409, "座位或学生已有同一时段的预约"),
    CANNOT_LEAVE(41006, 409, "当前状态不允许离座");
    public final int code, status;
    public final String message;

    Reason(int code, int status, String message) {
        this.code = code;
        this.status = status;
        this.message = message;
    }
}
