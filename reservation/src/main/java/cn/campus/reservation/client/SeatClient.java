package cn.campus.reservation.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "seat", url = "${clients.seat:http://seat:8080}")
public interface SeatClient {
  @GetMapping("/internal/seats/{id}")
  Seat seat(@PathVariable("id") long id);
}
