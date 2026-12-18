package cn.campus.notification.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.notification.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequireRole(Role.ADMIN)
public class InternalNoticeController {
    private final NoticeService service;

    public InternalNoticeController(NoticeService service) {
        this.service = service;
    }

    @PostMapping("/internal/notices")
    public Result<Void> deliver(@RequestBody Notice n) {
        service.deliver(n);

        return Result.ok(null);
    }
}
