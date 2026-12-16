package cn.campus.statistics.controller;

import cn.campus.core.aop.RequireRole;
import cn.campus.core.common.*;
import cn.campus.core.common.dto.Role;
import cn.campus.statistics.service.*;
import org.springframework.web.bind.annotation.*;

@RequireRole(Role.ADMIN)
@RestController
public class StatsController {
    private final StatisticsService service;

    public StatsController(StatisticsService service) {
        this.service = service;
    }

    @GetMapping("/admin/statistics")
    public Result<cn.campus.statistics.service.dto.Report> report(
            @RequestParam long from, @RequestParam long to) {
        return Result.ok(service.report(from, to));
    }

    @GetMapping("/admin/statistics/heatmap")
    public Result<PageResult<cn.campus.statistics.service.dto.SeatCell>> heatmap(
            @RequestParam long from,
            @RequestParam long to,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size) {
        return Result.ok(PageResult.of(service.report(from, to).heatmap(), page, size));
    }
}
