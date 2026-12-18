package cn.campus.reservation.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.mapper.po.ReservationPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface BookingMapper {
    @Select("select last_insert_id()")
    long nextId();

    @Insert(
            "insert into bookings(id,user_id,seat_id,slot,state,checked_at,left_at,deadline)"
                    + " values(#{id},#{userId},#{seatId},#{slot},#{state},#{checkedAt},#{leftAt},#{deadline})")
    void add(ReservationPo r);

    @Insert("insert into claims values(#{id},#{seatId},#{userId},#{slot})")
    void claim(ReservationPo r);

    @Delete("delete from claims where booking_id=#{id}")
    void release(long id);

    @Select(
            "select id,user_id,seat_id,slot,state,checked_at,left_at,deadline from bookings where"
                    + " id=#{id} for update")
    ReservationPo lock(long id);

    @Update(
            "update bookings set state=#{state},checked_at=#{checkedAt},left_at=#{leftAt} where"
                    + " id=#{id}")
    void update(ReservationPo r);

    @Select(
            "select id from bookings where state='RESERVED' and deadline<=#{now} order by deadline limit"
                    + " 100")
    List<Long> due(long now);

    @Select(
            "select id,user_id,seat_id,slot,state,checked_at,left_at,deadline from bookings where"
                    + " user_id=#{id} order by id desc limit #{size} offset #{offset}")
    List<Booking> mine(long id, long offset, int size);

    @Select(
            "select id,user_id,seat_id,slot,state,checked_at,left_at,deadline from bookings where"
                    + " slot>=#{from} and slot<#{to}")
    List<Booking> window(long from, long to);

    @Insert(
            "insert into delivery(event_key,user_id,kind,message,booking_id,slot)"
                    + " values(#{eventKey},#{userId},#{kind},#{message},#{bookingId},#{slot})")
    void enqueue(DeliveryEvent event);

    @Select(
            "select event_key,user_id,kind,message,booking_id,slot from delivery"
                    + " order by event_key limit 100")
    List<DeliveryEvent> pending();

    @Delete("delete from delivery where event_key=#{key}")
    void delivered(String key);

    @Select("select count(*) from bookings where user_id=#{id}")
    long countForStudent(long id);

    @Update("update booking_sequence set current_id=last_insert_id(current_id+1) where id=1")
    void advanceId();

    @Select("select seat_id from claims where slot=#{slot} order by seat_id")
    List<Long> occupied(long slot);

    @Select("select grace_seconds from booking_config where id=1")
    Integer graceSeconds();

    @Update("update booking_config set grace_seconds=#{seconds} where id=1")
    int updateGraceSeconds(@Param("seconds") int seconds);
}
