package cn.campus.reservation.dao;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.core.util.RedisUtil;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.mapper.*;
import cn.campus.reservation.mapper.po.ReservationPo;
import java.util.*;
import org.springframework.stereotype.*;

@Component
public final class ReservationDao {
    private final BookingMapper db;

    private final RedisUtil cache;

    public ReservationDao(BookingMapper db, RedisUtil cache) {
        this.cache = cache;
        this.db = db;
    }

    public void insert(Reservation r) {
        var row = ReservationPo.from(r);
        db.claim(row);
        db.add(row);
        cache.invalidateAfterCommit(key(r.slot()));
    }

    public long allocateId() {
        db.advanceId();
        return db.nextId();
    }

    public Reservation lock(long id) {
        var row = db.lock(id);
        return row == null ? null : row.domain();
    }

    public void update(Reservation next) {
        db.update(ReservationPo.from(next));
    }

    public void release(long id, long slot) {
        db.release(id);
        cache.invalidateAfterCommit(key(slot));
    }

    public void enqueue(DeliveryEvent event) {
        db.enqueue(event);
    }

    public PageResult<Booking> mine(long id, int page, int size) {
        long offset = PageResult.offset(page, size);
        return new PageResult<>(
                db.countForStudent(id), page, size, db.mine(id, offset, size));
    }

    public List<Booking> window(long from, long to) {
        return db.window(from, to);
    }

    public List<Long> due(long now) {
        return db.due(now);
    }

    public List<DeliveryEvent> pending() {
        return db.pending();
    }

    public void delivered(String key) {
        db.delivered(key);
    }

    private String key(long slot) {
        return "campus:reservation:occupied:" + slot;
    }

    public List<Long> occupied(long slot) {
        return cache.list(key(slot), Long.class, () -> db.occupied(slot));
    }

    public int graceSeconds() {
        Integer seconds = db.graceSeconds();
        return seconds == null ? 900 : seconds;
    }

    public int updateGraceSeconds(int seconds) {
        return db.updateGraceSeconds(seconds);
    }
}
