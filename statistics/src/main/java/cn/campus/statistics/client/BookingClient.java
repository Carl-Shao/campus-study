package cn.campus.statistics.client;

import cn.campus.core.common.dto.*;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "reservation", url = "${clients.reservation:http://reservation:8080}")
public interface BookingClient {
  @GetMapping("/internal/bookings")
  List<Booking> window(@RequestParam("from") long from, @RequestParam("to") long to);
}
