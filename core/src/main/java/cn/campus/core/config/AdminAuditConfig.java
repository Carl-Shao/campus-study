package cn.campus.core.config;

import cn.campus.core.aop.AuditAction;
import org.aopalliance.intercept.MethodInterceptor;
import org.springframework.aop.Advisor;
import org.springframework.aop.support.DefaultPointcutAdvisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.*;

@org.springframework.boot.autoconfigure.AutoConfiguration
@org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication(
    type = org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type.SERVLET)
public class AdminAuditConfig {
    private static final System.Logger LOG = System.getLogger("campus.admin.actions");

    @Bean
    @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
    public Advisor adminActionAdvisor() {
        var pointcut = AnnotationMatchingPointcut.forMethodAnnotation(AuditAction.class);
        MethodInterceptor audit = call -> {
            String action = call.getMethod().getAnnotation(AuditAction.class).value();
            try {
                Object result = call.proceed();
                LOG.log(System.Logger.Level.INFO, "Admin action {0} returned", action);
                return result;
            } catch (Throwable failure) {
                LOG.log(System.Logger.Level.WARNING, "Admin action {0} failed", action);
                throw failure;
            }
        };
        return new DefaultPointcutAdvisor(pointcut, audit);
    }

    @Bean
    public cn.campus.core.aop.RoleAspect roleAspect(cn.campus.core.util.JwtUtil jwt) {
        return new cn.campus.core.aop.RoleAspect(jwt);
    }
}
