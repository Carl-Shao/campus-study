package cn.campus.notification.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.notification.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class NoticeController {
    private final NoticeService service;

    public NoticeController(NoticeService service) {
        this.service = service;
    }

    @GetMapping("/notifications")
    public Result<List<Notice>> mine(@LoginUser long id) {
        return Result.ok(service.forStudent(id));
    }
}
