package cn.campus.core.client;

import cn.campus.core.common.dto.*;
import java.util.List;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "reservation")
public interface BookingClient {
    @GetMapping("/internal/bookings")
    cn.campus.core.common.Result<List<Booking>> window(
            @RequestParam("from") long from, @RequestParam("to") long to);
}
