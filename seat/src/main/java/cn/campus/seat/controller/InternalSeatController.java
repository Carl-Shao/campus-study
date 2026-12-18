package cn.campus.seat.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.seat.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequireRole(Role.ADMIN)
public class InternalSeatController {
    private final SeatService service;

    public InternalSeatController(SeatService service) {
        this.service = service;
    }

    @GetMapping("/internal/seats")
    public Result<List<Seat>> list() {
        return Result.ok(service.list());
    }

    @GetMapping("/internal/seats/{id}")
    public Result<Seat> get(@PathVariable long id) {
        return Result.ok(service.get(id));
    }
}
