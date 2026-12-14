package cn.campus.seat.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.seat.bo.*;
import cn.campus.seat.dao.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SeatService {
  private final SeatDao dao;

  public SeatService(SeatDao dao) {
    this.dao = dao;
  }

  @cn.campus.core.aop.AuditAction("seat.create")
  public void add(SeatAddress address) {
    if (!address.valid()) throw new ResponseStatusException(BAD_REQUEST, "座位地址不完整");
    try {
      dao.add(address);
    } catch (org.springframework.dao.DuplicateKeyException e) {
      throw new ResponseStatusException(CONFLICT, "座位编号重复");
    }
  }

  public List<Seat> list() {
    return dao.list();
  }

  public Seat get(long id) {
    return dao.require(id);
  }
}
