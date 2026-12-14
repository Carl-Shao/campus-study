package cn.campus.statistics.client;

import cn.campus.core.common.dto.*;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "seat", url = "${clients.seat:http://seat:8080}")
public interface SeatClient {
  @GetMapping("/internal/seats")
  List<Seat> list();
}
