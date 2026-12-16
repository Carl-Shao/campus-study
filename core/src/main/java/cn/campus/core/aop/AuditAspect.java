package cn.campus.core.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.core.annotation.Order;

@Aspect
@Order(2)
public class AuditAspect {
    private static final System.Logger LOG = System.getLogger("campus.admin.actions");

    @Around("@annotation(audit)")
    public Object audit(ProceedingJoinPoint call, AuditAction audit) throws Throwable {
        String action = audit.value();
        try {
            Object result = call.proceed();
            LOG.log(System.Logger.Level.INFO, "Admin action {0} returned", action);
            return result;
        } catch (Throwable failure) {
            LOG.log(System.Logger.Level.WARNING, "Admin action {0} failed", action);
            throw failure;
        }
    }
}
