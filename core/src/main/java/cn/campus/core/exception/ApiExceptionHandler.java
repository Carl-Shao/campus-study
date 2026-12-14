package cn.campus.core.exception;

import cn.campus.core.common.ErrorResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
  @ExceptionHandler(BusinessException.class)
  public ResponseEntity<ErrorResponse> domainError(BusinessException e) {
    return ResponseEntity.status(e.reason.status)
        .body(new ErrorResponse(e.reason.code, e.getMessage()));
  }

  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ErrorResponse> requestError(ResponseStatusException e) {
    int status = e.getStatusCode().value();
    return ResponseEntity.status(status)
        .body(
            new ErrorResponse(
                status, e.getReason() == null ? e.getStatusCode().toString() : e.getReason()));
  }
}
