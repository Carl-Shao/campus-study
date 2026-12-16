package cn.campus.seat.service;

import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import cn.campus.core.util.RedisUtil;
import cn.campus.seat.bo.StudySeat;
import cn.campus.seat.dao.SeatDao;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SeatService {
    private static final String KEY = "campus:seat:catalog";
    private final SeatDao dao;
    private final RedisUtil cache;

    public SeatService(SeatDao dao, RedisUtil cache) {
        this.dao = dao;
        this.cache = cache;
    }

    public List<Seat> list() {
        return cache.list(
                KEY, Seat.class, () -> dao.list().stream().map(StudySeat::view).toList());
    }

    public Seat get(long id) {
        return required(id).view();
    }

    @Transactional
    public void maintenance(long id, boolean enabled, String reason) {
        StudySeat seat = required(dao.lock(id));
        StudySeat next = seat.maintenance(enabled, reason);
        if (next != seat) dao.updateStatus(next);
        cache.invalidateAfterCommit(KEY);
    }

    private StudySeat required(long id) {
        return required(dao.find(id));
    }

    private StudySeat required(StudySeat seat) {
        if (seat == null) throw new BusinessException(Reason.SEAT_NOT_FOUND);
        return seat;
    }
}
