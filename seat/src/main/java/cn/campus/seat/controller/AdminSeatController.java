package cn.campus.seat.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.seat.bo.*;
import cn.campus.seat.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AdminSeatController(SeatService service) {
  @PostMapping("/admin/seats")
  public void add(@RequestBody cn.campus.seat.controller.vo.CreateSeatVo seat) {
    service.add(seat.address());
  }
}
