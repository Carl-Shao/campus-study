package cn.campus.seat.mapper.po;

import cn.campus.core.common.dto.Seat;

public record SeatPo(
    long id, String campus, String building, String floorName, String room, String label) {
  public Seat view() {
    return new Seat(id, campus, building, floorName, room, label);
  }
}
