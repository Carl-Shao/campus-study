package cn.campus.core.aop;

import cn.campus.core.common.dto.Role;
import java.lang.annotation.*;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface RequireRole {
    Role value();
}
