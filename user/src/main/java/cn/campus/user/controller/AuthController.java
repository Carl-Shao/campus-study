package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AuthController(AccountService service) {
    @PostMapping("/auth/register")
    public Result<Void> register(
            @jakarta.validation.Valid @RequestBody cn.campus.user.controller.vo.CredentialsVo body) {
        service.register(body.username(), body.password(), Role.STUDENT);

        return Result.ok(null);
    }

    @PostMapping("/auth/login")
    public Result<cn.campus.user.service.dto.LoginDto> login(
            @jakarta.validation.Valid @RequestBody cn.campus.user.controller.vo.CredentialsVo body) {
        return Result.ok(
                new cn.campus.user.service.dto.LoginDto(service.login(body.username(), body.password())));
    }

    @PostMapping("/auth/logout")
    public Result<Void> logout(
            @cn.campus.core.aop.LoginUser Identity user, @RequestHeader("Authorization") String bearer) {
        service.logout(bearer);
        return Result.ok(null);
    }
}
