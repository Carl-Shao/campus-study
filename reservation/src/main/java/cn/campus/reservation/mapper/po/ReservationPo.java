package cn.campus.reservation.mapper.po;

import cn.campus.core.common.dto.BookingState;
import cn.campus.reservation.bo.Reservation;

public record ReservationPo(
        long id,
        long userId,
        long seatId,
        long slot,
        BookingState state,
        Long checkedAt,
        Long leftAt,
        long deadline) {
    public static ReservationPo from(Reservation r) {
        return new ReservationPo(
                r.id(),
                r.userId(),
                r.seatId(),
                r.slot(),
                r.state(),
                r.checkedAt(),
                r.leftAt(),
                r.deadline());
    }

    public Reservation domain() {
        return new Reservation(
                id(), userId(), seatId(), slot(), state(), checkedAt(), leftAt(), deadline());
    }
}
