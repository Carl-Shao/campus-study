package cn.campus.core.config;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.exception.*;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@org.springframework.context.annotation.Configuration
@org.springframework.context.annotation.Import(cn.campus.core.exception.ApiExceptionHandler.class)
public class CampusMvc implements WebMvcConfigurer {
  @Override
  public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
    resolvers.add(new CurrentStudent());
  }

  private static class CurrentStudent implements HandlerMethodArgumentResolver {
    public boolean supportsParameter(MethodParameter p) {
      return p.hasParameterAnnotation(LoginUser.class) && p.getParameterType() == long.class;
    }

    public Object resolveArgument(
        MethodParameter p,
        ModelAndViewContainer container,
        NativeWebRequest request,
        WebDataBinderFactory binder) {
      try {
        long id = Long.parseLong(request.getHeader(LoginUser.HEADER));
        if (id > 0) return id;
      } catch (NumberFormatException ignored) {
      }
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "缺少有效的登录身份");
    }
  }
}
