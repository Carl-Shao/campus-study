package cn.campus.reservation.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.*;
import cn.campus.reservation.mapper.po.ReservationPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface BookingMapper {
  @Select("select next value for booking_seq")
  long nextId();

  @Insert(
      "insert into bookings"
          + " values(#{id},#{userId},#{seatId},#{slot},#{state},#{checkedAt},#{deadline})")
  void add(ReservationPo r);

  @Insert("insert into claims values(#{id},#{seatId},#{userId},#{slot})")
  void claim(ReservationPo r);

  @Delete("delete from claims where booking_id=#{id}")
  void release(long id);

  @Select("select * from bookings where id=#{id} for update")
  ReservationPo lock(long id);

  @Update("update bookings set state=#{state},checked_at=#{checkedAt} where id=#{id}")
  void update(ReservationPo r);

  @Select(
      "select id from bookings where state='BOOKED' and deadline<=#{now} order by deadline limit"
          + " 100")
  List<Long> due(long now);

  @Select(
      "select id,user_id,seat_id,slot,state,checked_at from bookings where user_id=#{id} order by"
          + " id desc")
  List<Booking> mine(long id);

  @Select(
      "select id,user_id,seat_id,slot,state,checked_at from bookings where slot>=#{from} and"
          + " slot<#{to}")
  List<Booking> window(long from, long to);

  @Insert("insert into delivery values(#{eventKey},#{userId},#{kind},#{message})")
  void enqueue(Notice notice);

  @Select("select * from delivery order by event_key limit 100")
  List<Notice> pending();

  @Delete("delete from delivery where event_key=#{key}")
  void delivered(String key);
}
