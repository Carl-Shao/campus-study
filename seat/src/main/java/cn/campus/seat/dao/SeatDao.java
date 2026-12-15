package cn.campus.seat.dao;

import cn.campus.core.common.dto.*;
import cn.campus.core.exception.*;
import cn.campus.seat.mapper.SeatMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public record SeatDao(SeatMapper mapper) {
    public Seat require(long id) {
        Seat s = mapper.get(id);
        if (s == null) throw new BusinessException(Reason.SEAT_NOT_FOUND);
        return s;
    }

    public List<Seat> list() {
        return mapper.list();
    }

    public void maintenance(long id, boolean enabled, String reason) {
        require(id);
        mapper.maintain(
                id, enabled ? SeatStatus.MAINTENANCE : SeatStatus.FREE, enabled ? reason : null);
    }
}
