package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequireRole(Role.ADMIN)
public record InternalAccountController(AccountService service) {
    @GetMapping("/internal/users/{id}")
    public Result<Account> account(@PathVariable long id) {
        return Result.ok(service.account(id));
    }

    @PostMapping("/internal/users/{id}/penalties/{key}")
    public Result<Void> penalty(@PathVariable long id, @PathVariable String key) {
        service.penalize(id, key);

        return Result.ok(null);
    }

    @PostMapping("/internal/users/names")
    public Result<List<UserName>> names(@RequestBody List<Long> ids) {
        return Result.ok(service.names(ids));
    }
}
