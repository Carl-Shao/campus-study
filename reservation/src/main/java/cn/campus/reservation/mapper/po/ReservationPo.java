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
        long deadline) {
    public static ReservationPo from(Reservation r) {
        return new ReservationPo(
                r.id(), r.userId(), r.seatId(), r.slot(), r.state(), r.checkedAt(), r.deadline());
    }

    public Reservation domain() {
        return new Reservation(id(), userId(), seatId(), slot(), state(), checkedAt(), deadline());
    }
}
