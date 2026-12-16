package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AccountController(AccountService service) {
    @GetMapping("/users/me")
    public Result<Account> me(@LoginUser Identity user) {
        return Result.ok(service.account(user.id()));
    }
}
