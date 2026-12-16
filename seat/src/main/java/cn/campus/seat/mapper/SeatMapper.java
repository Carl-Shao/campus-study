package cn.campus.seat.mapper;

import cn.campus.core.common.dto.*;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SeatMapper {
    String VIEW =
            "select s.id,r.campus,r.building,r.floor_name,r.room,s.label,s.room_id,case when"
                    + " s.has_power=1 then 'POWER' else 'STANDARD' end as"
                    + " type,s.status,s.seat_code,s.line_no,s.pos_x,s.pos_y,s.rotation,s.status_reason,r.enabled"
                    + " as room_enabled,r.open_time,r.close_time from seats s join study_rooms r on r.id=s.room_id ";

    @Select(VIEW + "order by s.room_id,s.id")
    List<Seat> list();

    @Select(VIEW + "where s.id=#{id}")
    Seat get(long id);

    @Update(
            "update seats set status=#{status},status_reason=#{reason} where id=#{id} and"
                    + " (status='MAINTENANCE' or #{status}='MAINTENANCE')")
    int maintain(long id, SeatStatus status, String reason);
}
