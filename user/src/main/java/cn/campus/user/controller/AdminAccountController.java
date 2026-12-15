package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@cn.campus.core.aop.RequireRole(cn.campus.core.common.dto.Role.ADMIN)
@RestController
public class AdminAccountController {
    private final AccountService service;

    public AdminAccountController(AccountService service) {
        this.service = service;
    }

    @cn.campus.core.aop.AuditAction("account.blacklist")
    @PutMapping("/admin/users/{id}/blacklist")
    public Result<Void> block(@PathVariable long id, @RequestParam boolean blocked) {
        service.block(id, blocked);

        return Result.ok(null);
    }

    @GetMapping("/admin/users")
    public Result<PageResult<Account>> users(
            @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "50") int size) {
        return Result.ok(service.page(page, size));
    }
}
