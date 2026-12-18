package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.controller.vo.CredentialsVo;
import cn.campus.user.service.*;
import java.util.*;

import cn.campus.user.service.dto.LoginDto;
import jakarta.validation.Valid;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class AuthController {
    private final AccountService service;

    public AuthController(AccountService service) {
        this.service = service;
    }

    @PostMapping("/auth/register")
    public Result<Void> register(
            @Valid @RequestBody CredentialsVo body) {
        service.register(body.username(), body.password(), Role.STUDENT);

        return Result.ok(null);
    }

    @PostMapping("/auth/login")
    public Result<LoginDto> login(
            @Valid @RequestBody cn.campus.user.controller.vo.CredentialsVo body) {
        return Result.ok(
                new LoginDto(service.login(body.username(), body.password())));
    }

    @PostMapping("/auth/logout")
    public Result<Void> logout(
            @LoginUser Identity user, @RequestHeader("Authorization") String bearer) {
        service.logout(bearer);
        return Result.ok(null);
    }
}
