package cn.campus.core.config;

import cn.campus.core.aop.AuditAspect;
import cn.campus.core.aop.RoleAspect;
import cn.campus.core.util.JwtUtil;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class AdminAuditConfig {
    @Bean
    public AuditAspect auditAspect() {
        return new AuditAspect();
    }

    @Bean
    public RoleAspect roleAspect(JwtUtil jwt) {
        return new RoleAspect(jwt);
    }
}
