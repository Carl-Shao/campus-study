package cn.campus.reservation.bo;

import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.Seat;

/** 校规策略。实现可根据账号、校区以及预约时段决定是否接收预约。 */
public interface BookingPolicy {
    void check(Account student, Seat seat, long slot);
}
