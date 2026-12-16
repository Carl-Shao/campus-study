package cn.campus.seat.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.aop.AuditAction;
import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.*;
import cn.campus.seat.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RequireRole(Role.ADMIN)
@RestController
public class AdminSeatController {
    private final SeatService service;

    public AdminSeatController(SeatService service) {
        this.service = service;
    }

    public record Maintenance(
            @jakarta.validation.constraints.NotNull Boolean enabled,
            @jakarta.validation.constraints.Size(max = 255) String reason) {}

    @AuditAction("seat.maintenance")
    @PutMapping("/admin/seats/{id}/maintenance")
    public Result<Void> maintain(
            @PathVariable long id, @jakarta.validation.Valid @RequestBody Maintenance body) {
        service.maintenance(id, body.enabled(), body.reason());
        return Result.ok(null);
    }
}
