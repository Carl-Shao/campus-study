package cn.campus.core.exception;

public final class BusinessException extends RuntimeException {
    public final Reason reason;

    public BusinessException(Reason reason) {
        this(reason, reason.message);
    }

    public BusinessException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }
}
