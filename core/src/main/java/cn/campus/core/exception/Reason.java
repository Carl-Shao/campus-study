package cn.campus.core.exception;

public enum Reason {
  INVALID_SLOT(41001, 400, "请选择七天内尚未结束的整点时段"),
  CHECK_IN_CLOSED(41002, 409, "当前状态或时间不允许签到"),
  CANNOT_CANCEL(41003, 409, "预约不能取消"),
  BLACKLISTED(41004, 403, "账号已列入黑名单"),
  SLOT_TAKEN(41005, 409, "座位或学生已有同一时段的预约");
  public final int code, status;
  public final String message;

  Reason(int code, int status, String message) {
    this.code = code;
    this.status = status;
    this.message = message;
  }
}
