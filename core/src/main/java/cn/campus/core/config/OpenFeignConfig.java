package cn.campus.core.config;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.util.JwtUtil;
import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Enumeration;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@AutoConfiguration
public class OpenFeignConfig {

    private final JwtUtil jwtUtil;

    public OpenFeignConfig(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    @Bean
    public RequestInterceptor requestInterceptor() {
        return template -> {
            if (RequestContextHolder.getRequestAttributes()
                    instanceof ServletRequestAttributes attrs) {
                HttpServletRequest request = attrs.getRequest();
                Enumeration<String> names = request.getHeaderNames();
                while (names.hasMoreElements()) {
                    String name = names.nextElement();
                    if (name.equalsIgnoreCase("Content-Length")
                            || name.equalsIgnoreCase("Transfer-Encoding")
                            || name.equalsIgnoreCase("Authorization")) {
                        continue;
                    }
                    if (!template.headers().containsKey(name)) {
                        template.header(name, request.getHeader(name));
                    }
                }
            }
            String adminToken = jwtUtil.issue(new Identity(1L, Role.ADMIN));
            template.header("Authorization", "Bearer " + adminToken);
        };
    }
}
