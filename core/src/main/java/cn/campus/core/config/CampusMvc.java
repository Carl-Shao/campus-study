package cn.campus.core.config;

import cn.campus.core.aop.*;
import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import cn.campus.core.util.JwtUtil;
import jakarta.servlet.http.*;
import java.util.List;
import org.springframework.boot.autoconfigure.*;
import org.springframework.boot.autoconfigure.condition.*;
import org.springframework.context.annotation.Import;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.method.support.*;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;

@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Import(ApiExceptionHandler.class)
public class CampusMvc implements WebMvcConfigurer {
  private final JwtUtil jwt;

  public CampusMvc(JwtUtil jwt) {
    this.jwt = jwt;
  }

  public void addInterceptors(InterceptorRegistry registry) {
    registry.addInterceptor(
        new HandlerInterceptor() {
          public boolean preHandle(
              HttpServletRequest req, HttpServletResponse res, Object handler) {
            if (handler instanceof HandlerMethod method) {
              RequireRole rule = method.getMethodAnnotation(RequireRole.class);
              if (rule == null) rule = method.getBeanType().getAnnotation(RequireRole.class);
              if (rule != null
                  && jwt.verifyBearer(req.getHeader("Authorization")).role() != rule.value())
                throw new BusinessException(Reason.FORBIDDEN);
            }
            return true;
          }
        });
  }

  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> list) {
    list.add(
        new HandlerMethodArgumentResolver() {
          public boolean supportsParameter(MethodParameter p) {
            return p.hasParameterAnnotation(LoginUser.class)
                && (p.getParameterType() == long.class || p.getParameterType() == Identity.class);
          }

          public Object resolveArgument(
              MethodParameter p,
              ModelAndViewContainer c,
              NativeWebRequest req,
              WebDataBinderFactory b) {
            Identity user = jwt.verifyBearer(req.getHeader("Authorization"));
            return p.getParameterType() == Identity.class ? user : user.id();
          }
        });
  }
}
