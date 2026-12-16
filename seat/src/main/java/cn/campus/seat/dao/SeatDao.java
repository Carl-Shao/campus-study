package cn.campus.seat.dao;

import cn.campus.seat.bo.StudySeat;
import cn.campus.seat.mapper.SeatMapper;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public record SeatDao(SeatMapper mapper) {
    public StudySeat find(long id) {
        return mapper.get(id);
    }

    public StudySeat lock(long id) {
        return mapper.lock(id);
    }

    public List<StudySeat> list() {
        return mapper.list();
    }

    public void updateStatus(StudySeat seat) {
        mapper.updateStatus(seat);
    }
}
