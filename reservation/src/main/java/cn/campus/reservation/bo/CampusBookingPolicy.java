package cn.campus.reservation.bo;

import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.exception.*;
import org.springframework.stereotype.Component;

@Component
public final class CampusBookingPolicy implements BookingPolicy {
    public void check(Account student, Seat seat, long slot) {
        if (!seat.roomEnabled() || seat.status() == SeatStatus.MAINTENANCE)
            throw new BusinessException(Reason.SEAT_DISABLED);
        if (student.blocked()) throw new BusinessException(Reason.BLACKLISTED);
        // TODO(练习): 按校区时区和自习室开放时间校验 slot。
    }
}
