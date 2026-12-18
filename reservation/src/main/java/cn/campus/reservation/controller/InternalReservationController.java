package cn.campus.reservation.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequireRole(Role.ADMIN)
public class InternalReservationController {
    private final ReservationService service;

    public InternalReservationController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/internal/bookings")
    public Result<List<Booking>> window(@RequestParam long from, @RequestParam long to) {
        return Result.ok(service.window(from, to));
    }
}
