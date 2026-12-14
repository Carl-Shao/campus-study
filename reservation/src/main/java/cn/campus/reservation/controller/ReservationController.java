package cn.campus.reservation.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.service.*;
import cn.campus.reservation.service.dto.ReservationDto;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record ReservationController(ReservationService service) {
  @PostMapping("/reservations")
  public ReservationDto create(
      @cn.campus.core.aop.LoginUser long id,
      @RequestBody cn.campus.reservation.controller.vo.CreateReservationVo body) {
    return ReservationDto.from(service.create(id, body.seatId(), body.slot()));
  }

  @GetMapping("/reservations")
  public List<Booking> mine(@cn.campus.core.aop.LoginUser long id) {
    return service.mine(id);
  }

  @PostMapping("/reservations/{id}/check-in")
  public ReservationDto checkIn(@PathVariable long id, @cn.campus.core.aop.LoginUser long student) {
    return ReservationDto.from(service.checkIn(id, student));
  }

  @PostMapping("/reservations/{id}/cancel")
  public ReservationDto cancel(@PathVariable long id, @cn.campus.core.aop.LoginUser long student) {
    return ReservationDto.from(service.cancel(id, student));
  }
}
