package cn.campus.seat.service;

import cn.campus.core.common.dto.*;
import cn.campus.core.util.RedisUtil;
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
        return cache.list(KEY, Seat.class, dao::list);
    }

    public Seat get(long id) {
        return dao.require(id);
    }

    @Transactional
    public void maintenance(long id, boolean enabled, String reason) {
        dao.maintenance(id, enabled, reason);
        cache.invalidateAfterCommit(KEY);
    }
}
