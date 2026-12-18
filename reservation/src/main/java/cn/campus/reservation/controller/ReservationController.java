package cn.campus.reservation.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.LoginUser;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.service.*;
import cn.campus.reservation.service.dto.ReservationDto;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class ReservationController {
    private final ReservationService service;

    public ReservationController(ReservationService service) {
        this.service = service;
    }

    @PostMapping("/reservations")
    public Result<ReservationDto> create(
            @LoginUser long id,
            @RequestBody cn.campus.reservation.controller.vo.CreateReservationVo body) {
        return Result.ok(ReservationDto.from(service.create(id, body.seatId(), body.slot())));
    }

    @GetMapping("/reservations")
    public Result<PageResult<Booking>> mine(
            @LoginUser long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Result.ok(service.mine(id, page, size));
    }

    @PostMapping("/reservations/{id}/check-in")
    public Result<ReservationDto> checkIn(
            @PathVariable long id, @LoginUser long student) {
        return Result.ok(ReservationDto.from(service.checkIn(id, student)));
    }

    @PostMapping("/reservations/{id}/cancel")
    public Result<ReservationDto> cancel(
            @PathVariable long id, @LoginUser long student) {
        return Result.ok(ReservationDto.from(service.cancel(id, student)));
    }

    @PostMapping({"/reservations/{id}/leave", "/reservations/{id}/check-out"})
    public Result<ReservationDto> leave(
            @PathVariable long id, @LoginUser long student) {
        return Result.ok(ReservationDto.from(service.leave(id, student)));
    }

    @GetMapping("/reservations/occupancy")
    public Result<List<Long>> occupied(
            @LoginUser long student, @RequestParam long slot) {
        return Result.ok(service.occupied(slot));
    }
}
