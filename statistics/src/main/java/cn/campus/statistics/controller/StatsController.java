package cn.campus.statistics.controller;

import cn.campus.statistics.service.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record StatsController(StatisticsService service) {
  @GetMapping("/admin/statistics")
  public cn.campus.statistics.service.dto.Report report(
      @RequestParam long from, @RequestParam long to) {
    return service.report(from, to);
  }
}
