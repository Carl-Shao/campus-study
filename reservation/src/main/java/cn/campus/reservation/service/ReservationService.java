package cn.campus.reservation.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.client.*;
import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.dao.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@Service
public class ReservationService {
    private final ReservationDao dao;
    private final BookingPolicy policy;
    private final UserClient users;
    private final SeatClient seats;

    public ReservationService(
            ReservationDao dao, UserClient users, SeatClient seats, BookingPolicy policy) {
        this.policy = policy;
        this.dao = dao;
        this.users = users;
        this.seats = seats;
    }

    @org.springframework.beans.factory.annotation.Value("${booking.grace-seconds:900}")
    private int graceSeconds;

    @jakarta.annotation.PostConstruct
    void validatePolicy() {
        if (graceSeconds < 1 || graceSeconds > 3600)
            throw new IllegalArgumentException("booking.grace-seconds must be 1..3600");
    }

    private long now() {
        return java.time.Instant.now().getEpochSecond();
    }

    @Transactional
    public Reservation create(long student, long seat, long slot) {
        Account account = users.account(student).data();
        Seat selected;
        try {
            selected = seats.seat(seat).data();
        } catch (feign.FeignException.NotFound e) {
            throw new cn.campus.core.exception.BusinessException(
                    cn.campus.core.exception.Reason.SEAT_NOT_FOUND);
        }
        policy.check(account, selected, slot);
        Reservation r = Reservation.reserve(dao.allocateId(), student, seat, slot, now(), graceSeconds);
        dao.create(r);
        return r;
    }

    @Transactional
    public Reservation checkIn(long id, long student) {
        Reservation r = dao.owned(id, student).checkIn(now());
        dao.save(r);
        return r;
    }

    @Transactional
    public Reservation cancel(long id, long student) {
        Reservation r = dao.owned(id, student).cancel(now());
        dao.save(r);
        return r;
    }

    @Transactional
    public void expire(long id) {
        Reservation current = dao.lock(id);
        Reservation next = current.expire(now());
        if (next == current) return;
        dao.save(next);
        dao.event(next, "EXPIRED", "超时未签到，座位已释放");
        dao.event(next, "PENALTY", "违约扣分");
    }

    public cn.campus.core.common.PageResult<Booking> mine(long id, int page, int size) {
        return dao.mine(id, page, size);
    }

    public List<Booking> window(long from, long to) {
        return dao.window(from, to);
    }

    public List<Long> occupied(long slot) {
        if (!cn.campus.core.util.HourSlots.aligned(slot))
            throw new cn.campus.core.exception.BusinessException(
                    cn.campus.core.exception.Reason.INVALID_SLOT);
        return dao.occupied(slot);
    }
}
