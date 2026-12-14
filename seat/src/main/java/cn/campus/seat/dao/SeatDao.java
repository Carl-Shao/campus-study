package cn.campus.seat.dao;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.seat.mapper.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class SeatDao {
  private final SeatMapper db;

  public SeatDao(SeatMapper db) {
    this.db = db;
  }

  public Seat require(long id) {
    var seat = db.get(id);
    if (seat == null) throw new ResponseStatusException(NOT_FOUND, "座位不存在");
    return seat.view();
  }

  public List<Seat> list() {
    return db.list().stream().map(cn.campus.seat.mapper.po.SeatPo::view).toList();
  }

  public void add(cn.campus.seat.bo.SeatAddress address) {
    db.add(address);
  }
}
