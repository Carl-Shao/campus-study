package cn.campus.reservation.bo;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.exception.*;
import cn.campus.core.util.HourSlots;

public record Reservation(
    long id, long userId, long seatId, long slot, String state, Long checkedAt, long deadline) {
  public static final long HOUR = HourSlots.SECONDS;

  public static Reservation reserve(
      long id, long student, long seat, long slot, long now, int graceSeconds) {
    if (!HourSlots.aligned(slot) || slot <= now - HOUR || slot > now + 7 * 24 * HOUR)
      throw new BusinessException(Reason.INVALID_SLOT);
    long deadline = Math.min(slot + HOUR, Math.max(slot, now) + graceSeconds);
    return new Reservation(id, student, seat, slot, "BOOKED", null, deadline);
  }

  public Reservation checkIn(long now) {
    if (!state.equals("BOOKED") || now < slot || now >= deadline)
      throw new BusinessException(Reason.CHECK_IN_CLOSED);
    return with("CHECKED_IN", now);
  }

  public Reservation cancel(long now) {
    if (!state.equals("BOOKED") || now >= deadline)
      throw new BusinessException(Reason.CANNOT_CANCEL);
    return with("CANCELLED", null);
  }

  public Reservation expire(long now) {
    return state.equals("BOOKED") && now >= deadline ? with("EXPIRED", null) : this;
  }

  private Reservation with(String state, Long checked) {
    return new Reservation(id, userId, seatId, slot, state, checked, deadline);
  }
}
