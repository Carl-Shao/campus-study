package cn.campus.reservation.service.dto;

import cn.campus.reservation.bo.Reservation;

public record ReservationDto(
    long id, long userId, long seatId, long slot, String state, Long checkedAt, long deadline) {
  public static ReservationDto from(Reservation r) {
    return new ReservationDto(
        r.id(), r.userId(), r.seatId(), r.slot(), r.state(), r.checkedAt(), r.deadline());
  }
}
