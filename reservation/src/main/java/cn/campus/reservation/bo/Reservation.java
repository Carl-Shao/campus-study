package cn.campus.reservation.bo;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.BookingState;
import cn.campus.core.exception.*;
import cn.campus.core.util.HourSlots;

public record Reservation(
        long id,
        long userId,
        long seatId,
        long slot,
        BookingState state,
        Long checkedAt,
        long deadline) {
    public static final long HOUR = HourSlots.SECONDS;

    public static Reservation reserve(
            long id, long student, long seat, long slot, long now, int graceSeconds) {
        if (!HourSlots.bookable(slot, now)) throw new BusinessException(Reason.INVALID_SLOT);
        long deadline = Math.min(HourSlots.end(slot), Math.max(slot, now) + graceSeconds);
        return new Reservation(id, student, seat, slot, BookingState.RESERVED, null, deadline);
    }

    public Reservation checkIn(long now) {
        if (!(state == BookingState.RESERVED) || now < slot || now >= deadline)
            throw new BusinessException(Reason.CHECK_IN_CLOSED);
        return with(BookingState.CHECKED_IN, now);
    }

    public Reservation cancel(long now) {
        if (!(state == BookingState.RESERVED) || now >= deadline)
            throw new BusinessException(Reason.CANNOT_CANCEL);
        return with(BookingState.CANCELLED, null);
    }

    public Reservation expire(long now) {
        return (state == BookingState.RESERVED) && now >= deadline
                ? with(BookingState.EXPIRED, null)
                : this;
    }

    private Reservation with(BookingState state, Long checked) {
        return new Reservation(id, userId, seatId, slot, state, checked, deadline);
    }
}
