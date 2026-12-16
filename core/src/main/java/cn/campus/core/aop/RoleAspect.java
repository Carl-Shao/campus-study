package cn.campus.core.aop;

import cn.campus.core.exception.*;
import cn.campus.core.util.JwtUtil;
import org.aspectj.lang.annotation.*;
import org.springframework.core.annotation.Order;
import org.springframework.web.context.request.*;

// 明确顺序，先校验权限、再审计调用，否则无权请求也会被记一条"调用/失败"
@Aspect
@Order(1)
public class RoleAspect {
    private final JwtUtil jwt;

    public RoleAspect(JwtUtil jwt) {
        this.jwt = jwt;
    }

    @Before("@within(rule)")
    public void checkClass(RequireRole rule) {
        check(rule);
    }

    @Before("@annotation(rule)")
    public void checkMethod(RequireRole rule) {
        check(rule);
    }

    private void check(RequireRole rule) {
        var req = ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        if (jwt.verifyBearer(req.getHeader("Authorization")).role() != rule.value())
            throw new BusinessException(Reason.FORBIDDEN);
    }
}
