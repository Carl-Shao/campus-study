package cn.campus.reservation.dao;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.mapper.*;
import cn.campus.reservation.mapper.po.ReservationPo;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class ReservationDao {
  private final BookingMapper db;

  public ReservationDao(BookingMapper db) {
    this.db = db;
  }

  public Reservation owned(long id, long student) {
    Reservation r = lock(id);
    if (r == null || r.userId() != student) throw new ResponseStatusException(NOT_FOUND);
    return r;
  }

  public void create(Reservation r) {
    var row = ReservationPo.from(r);
    try {
      db.claim(row);
    } catch (org.springframework.dao.DuplicateKeyException e) {
      throw new BusinessException(Reason.SLOT_TAKEN);
    }
    db.add(row);
    event(r, "RESERVED", "预约成功");
  }

  public void event(Reservation r, String kind, String message) {
    db.enqueue(
        new Notice("booking-" + r.id() + "-" + kind, r.userId(), kind, message + " #" + r.id()));
  }

  public long allocateId() {
    return db.nextId();
  }

  public Reservation lock(long id) {
    var row = db.lock(id);
    return row == null ? null : row.domain();
  }

  public void save(Reservation next) {
    db.update(ReservationPo.from(next));
    if (next.state().equals("CANCELLED") || next.state().equals("EXPIRED")) db.release(next.id());
  }

  public List<Booking> mine(long id) {
    return db.mine(id);
  }

  public List<Booking> window(long from, long to) {
    return db.window(from, to);
  }

  public List<Long> due(long now) {
    return db.due(now);
  }

  public List<Notice> pending() {
    return db.pending();
  }

  public void delivered(String key) {
    db.delivered(key);
  }
}
