package cn.campus.core.exception;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.Result;
import jakarta.validation.ConstraintViolationException;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

public class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    public void businessExceptionTest() {
        ResponseEntity<Result<Void>> response =
                handler.business(new BusinessException(Reason.SEAT_NOT_FOUND));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(Reason.SEAT_NOT_FOUND.code, response.getBody().errno());
        assertEquals(Reason.SEAT_NOT_FOUND.message, response.getBody().errmsg());
    }

    @Test
    public void customBusinessMessageTest() {
        ResponseEntity<Result<Void>> response =
                handler.business(new BusinessException(Reason.SLOT_TAKEN, "custom"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("custom", response.getBody().errmsg());
        assertEquals(Reason.SLOT_TAKEN.code, response.getBody().errno());
    }

    @Test
    public void validationExceptionTest() {
        ResponseEntity<Result<Void>> response =
                handler.validation(new ConstraintViolationException("bad", Set.of()));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(Reason.INVALID_PARAMETER.code, response.getBody().errno());
    }

    @Test
    public void unexpectedExceptionTest() {
        ResponseEntity<Result<Void>> response = handler.unexpected(new RuntimeException("boom"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(Reason.INTERNAL_ERROR.code, response.getBody().errno());
    }
}
