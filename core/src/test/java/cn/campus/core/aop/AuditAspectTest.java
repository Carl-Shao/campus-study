package cn.campus.core.aop;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.lang.reflect.Method;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.Test;

public class AuditAspectTest {

    static class Target {
        @AuditAction("test.action")
        public String run() {
            return "ok";
        }
    }

    @Test
    public void auditSuccessTest() throws Throwable {
        Method method = Target.class.getMethod("run");
        AuditAction annotation = method.getAnnotation(AuditAction.class);
        ProceedingJoinPoint call = mock(ProceedingJoinPoint.class);
        when(call.proceed()).thenReturn("result");

        Object result = new AuditAspect().audit(call, annotation);
        assertEquals("result", result);
        verify(call).proceed();
    }

    @Test
    public void auditFailureTest() throws Throwable {
        Method method = Target.class.getMethod("run");
        AuditAction annotation = method.getAnnotation(AuditAction.class);
        ProceedingJoinPoint call = mock(ProceedingJoinPoint.class);
        when(call.proceed()).thenThrow(new IllegalStateException("boom"));

        IllegalStateException ex =
                assertThrows(IllegalStateException.class, () -> new AuditAspect().audit(call, annotation));
        assertEquals("boom", ex.getMessage());
    }
}
