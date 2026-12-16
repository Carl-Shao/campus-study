package cn.campus.reservation.bo;

import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.exception.*;
import cn.campus.core.util.HourSlots;
import java.time.*;
import org.springframework.stereotype.Component;

@Component
public final class CampusBookingPolicy implements BookingPolicy {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    public void check(Account student, Seat seat, long slot) {
        if (!seat.roomEnabled() || seat.status() == SeatStatus.MAINTENANCE)
            throw new BusinessException(Reason.SEAT_DISABLED);
        if (student.blocked()) throw new BusinessException(Reason.BLACKLISTED);
        if (!openAt(seat, slot)) throw new BusinessException(Reason.SEAT_CLOSED);
    }

    private boolean openAt(Seat seat, long slot) {
        if (seat.openTime() == null || seat.closeTime() == null) return false;

        LocalDateTime start = LocalDateTime.ofInstant(Instant.ofEpochSecond(slot), ZONE);
        LocalDateTime end =
                LocalDateTime.ofInstant(Instant.ofEpochSecond(HourSlots.end(slot)), ZONE);
        LocalDate day = start.toLocalDate();

        return within(start, end, day, seat.openTime(), seat.closeTime())
                || within(start, end, day.minusDays(1), seat.openTime(), seat.closeTime());
    }

    private boolean within(
            LocalDateTime start,
            LocalDateTime end,
            LocalDate day,
            LocalTime open,
            LocalTime close) {
        LocalDateTime opening = day.atTime(open);
        LocalDateTime closing =
                close.isBefore(open) ? day.plusDays(1).atTime(close) : day.atTime(close);
        return !start.isBefore(opening) && !end.isAfter(closing);
    }
}
