package cn.campus.seat.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.seat.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record SeatController(SeatService service) {
    @GetMapping("/seats")
    public Result<List<Seat>> list(@LoginUser Identity user) {
        return Result.ok(service.list());
    }
}
