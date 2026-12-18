package cn.campus.reservation.service;

import cn.campus.core.client.*;
import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import cn.campus.core.util.HourSlots;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.dao.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.Transactional;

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
            throw new BusinessException(
                    Reason.SEAT_NOT_FOUND);
        }
        long now = now();
        if (!HourSlots.bookable(slot, now)) throw new BusinessException(Reason.INVALID_SLOT);
        policy.check(account, selected, slot);
        Reservation r =
                Reservation.reserve(dao.allocateId(), student, seat, slot, now, dao.graceSeconds());
        try {
            dao.insert(r);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(
                    Reason.SLOT_TAKEN, "座位 " + seat + " 或该学生在此时段已有预约");
        }
        dao.enqueue(r.reservedEvent());
        return r;
    }

    @Transactional
    public Reservation checkIn(long id, long student) {
        Reservation r = locked(id).requireOwner(student).checkIn(now());
        persist(r);
        dao.enqueue(r.checkInEvent());
        return r;
    }

    @Transactional
    public Reservation cancel(long id, long student) {
        Reservation r = locked(id).requireOwner(student).cancel(now());
        persist(r);
        return r;
    }

    @Transactional
    public Reservation leave(long id, long student) {
        Reservation r = locked(id).requireOwner(student).leave(now());
        persist(r);
        return r;
    }

    @Transactional
    public void expire(long id) {
        Reservation current = dao.lock(id);
        if (current == null) return;
        Reservation next = current.expire(now());
        if (next == current) return;
        persist(next);
        next.expiredEvents().forEach(dao::enqueue);
    }

    public PageResult<Booking> mine(long id, int page, int size) {
        return dao.mine(id, page, size);
    }

    public List<Booking> window(long from, long to) {
        return dao.window(from, to);
    }

    public List<Long> occupied(long slot) {
        if (!HourSlots.aligned(slot))
            throw new BusinessException(
                    Reason.INVALID_SLOT);
        return dao.occupied(slot);
    }

    public int graceSeconds() {
        return dao.graceSeconds();
    }

    @Transactional
    public void updateGraceSeconds(int seconds) {
        if (seconds < 1 || seconds > 3600)
            throw new BusinessException(
                    Reason.INVALID_PARAMETER, "签到宽限时间必须在 1~3600 秒之间");
        dao.updateGraceSeconds(seconds);
    }

    private Reservation locked(long id) {
        Reservation r = dao.lock(id);
        if (r == null) throw new BusinessException(Reason.NOT_FOUND);
        return r;
    }

    private void persist(Reservation next) {
        dao.update(next);
        if (next.releasesSeat()) dao.release(next.id(), next.slot());
    }
}
