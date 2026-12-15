package cn.campus.core.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "seat")
public interface SeatClient {
    @GetMapping("/internal/seats/{id}")
    cn.campus.core.common.Result<Seat> seat(@PathVariable("id") long id);

    @GetMapping("/internal/seats")
    cn.campus.core.common.Result<java.util.List<Seat>> list();
}
