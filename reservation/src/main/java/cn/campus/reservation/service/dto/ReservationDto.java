package cn.campus.reservation.service.dto;

import cn.campus.core.common.dto.BookingState;
import cn.campus.reservation.bo.Reservation;

public record ReservationDto(
        long id,
        long userId,
        long seatId,
        long slot,
        BookingState state,
        Long checkedAt,
        Long leftAt,
        long deadline) {
    public static ReservationDto from(Reservation r) {
        return new ReservationDto(
                r.id(),
                r.userId(),
                r.seatId(),
                r.slot(),
                r.state(),
                r.checkedAt(),
                r.leftAt(),
                r.deadline());
    }
}
