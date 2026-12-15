package cn.campus.core.exception;

import cn.campus.core.common.Result;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<Result<Void>> business(BusinessException e) {
        return ResponseEntity.status(e.reason.status).body(Result.fail(e.reason.code, e.getMessage()));
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<Result<Void>> validation(ConstraintViolationException e) {
        return business(new BusinessException(Reason.INVALID_PARAMETER));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest req) {
        Reason reason =
            switch (status.value()) {
                case 400 -> Reason.INVALID_PARAMETER;
                case 401 -> Reason.UNAUTHENTICATED;
                case 403 -> Reason.FORBIDDEN;
                case 404 -> Reason.NOT_FOUND;
                default -> null;
            };
        String detail =
            e instanceof org.springframework.web.server.ResponseStatusException x
                ? x.getReason()
                : null;
        return new ResponseEntity<>(
            Result.fail(
                reason == null ? status.value() : reason.code,
                detail != null ? detail : reason != null ? reason.message : status.toString()),
            headers,
            status);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Result<Void>> unexpected(Exception ex) {
        logger.error("Unhandled request failure", ex);
        return business(new BusinessException(Reason.INTERNAL_ERROR));
    }
}
