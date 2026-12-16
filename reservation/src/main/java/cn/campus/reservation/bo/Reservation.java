package cn.campus.reservation.bo;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.BookingState;
import cn.campus.core.common.dto.Notice;
import cn.campus.core.exception.*;
import cn.campus.core.util.HourSlots;
import java.util.*;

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

    public Reservation requireOwner(long student) {
        if (userId != student) throw new BusinessException(Reason.NOT_FOUND);
        return this;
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

    public boolean releasesSeat() {
        return state == BookingState.CANCELLED || state == BookingState.EXPIRED;
    }

    public Notice reservedNotice() {
        return notice("RESERVED", "预约成功");
    }

    public List<Notice> expiredNotices() {
        return List.of(
                notice("EXPIRED", "超时未签到，座位已释放"),
                notice("PENALTY", "违约扣分"));
    }

    private Notice notice(String kind, String message) {
        return new Notice("booking-" + id + "-" + kind, userId, kind, message + " #" + id);
    }

    private Reservation with(BookingState state, Long checked) {
        return new Reservation(id, userId, seatId, slot, state, checked, deadline);
    }
}
