package cn.campus.reservation.controller;

import cn.campus.core.aop.AuditAction;
import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.Result;
import cn.campus.core.common.dto.Role;
import cn.campus.reservation.controller.vo.BookingConfigVo;
import cn.campus.reservation.service.ReservationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RequireRole(Role.ADMIN)
@RestController
public class AdminBookingConfigController {

    private final ReservationService service;

    public AdminBookingConfigController(ReservationService service) {
        this.service = service;
    }

    @GetMapping("/admin/booking-config")
    public Result<BookingConfigVo> get() {
        return Result.ok(new BookingConfigVo(service.graceSeconds()));
    }

    @AuditAction("booking.config")
    @PutMapping("/admin/booking-config")
    public Result<Void> update(@Valid @RequestBody BookingConfigVo body) {
        service.updateGraceSeconds(body.graceSeconds());
        return Result.ok(null);
    }
}
