package cn.campus.core.aop;

import cn.campus.core.exception.*;
import cn.campus.core.util.JwtUtil;
import org.aspectj.lang.annotation.*;
import org.springframework.web.context.request.*;

@Aspect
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
        var req =
                ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest();
        if (jwt.verifyBearer(req.getHeader("Authorization")).role() != rule.value())
            throw new BusinessException(Reason.FORBIDDEN);
    }
}
