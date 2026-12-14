package cn.campus.seat.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.seat.bo.*;
import cn.campus.seat.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record InternalSeatController(SeatService service) {
  @GetMapping("/internal/seats")
  public List<Seat> list() {
    return service.list();
  }

  @GetMapping("/internal/seats/{id}")
  public Seat get(@PathVariable long id) {
    return service.get(id);
  }
}
