package cn.campus.core.exception;

public final class BusinessException extends RuntimeException {
  public final Reason reason;

  public BusinessException(Reason reason) {
    super(reason.message);
    this.reason = reason;
  }
}
