package cn.campus.user.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.user.bo.CreditEvent;
import cn.campus.user.mapper.po.AccountPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountMapper {
  @Insert("insert into accounts(username,password_hash,role) values(#{name},#{hash},#{role})")
  void create(String name, String hash, Role role);

  @Select("select password_hash from accounts where username=#{name}")
  String hash(String name);

  @Select(
      "select id,username,role,credit,blocked,consecutive_no_shows from accounts"
          + " where username=#{name}")
  AccountPo named(String name);

  @Select(
      "select id,username,role,credit,blocked,consecutive_no_shows from accounts where id=#{id}")
  AccountPo get(long id);

  @Select(
      "select id,username,role,credit,blocked,consecutive_no_shows from accounts where id=#{id}"
          + " for update")
  AccountPo lock(long id);

  @Select("select count(*) from account_events where event_key=#{key}")
  int applied(String key);

  @Insert(
      "insert into account_events(event_key,user_id,booking_id,slot,kind,points)"
          + " values(#{eventKey},#{userId},#{bookingId},#{slot},#{kind},#{points})")
  void recordEvent(
      @Param("eventKey") String eventKey,
      @Param("userId") long userId,
      @Param("bookingId") Long bookingId,
      @Param("slot") Long slot,
      @Param("kind") String kind,
      @Param("points") int points);

  @Select(
      "select event_key,user_id,booking_id,slot,kind from account_events"
          + " where user_id=#{id} order by slot,booking_id,event_key")
  List<CreditEvent> events(long id);

  @Insert(
      "insert into penalties(event_key,user_id,points,reason)"
          + " values(#{eventKey},#{userId},#{points},#{reason})")
  void recordPenalty(
      @Param("eventKey") String eventKey,
      @Param("userId") long userId,
      @Param("points") int points,
      @Param("reason") String reason);

  @Update(
      "update accounts set credit=#{credit},blocked=#{blocked},"
          + "consecutive_no_shows=#{consecutiveNoShows} where id=#{id}")
  void save(
      @Param("id") long id,
      @Param("credit") int credit,
      @Param("blocked") boolean blocked,
      @Param("consecutiveNoShows") int consecutiveNoShows);

  @Insert(
      "insert into pending_notice(event_key,user_id,kind,message)"
          + " values(#{eventKey},#{userId},#{kind},#{message})")
  void enqueue(Notice n);

  @Select("select event_key,user_id,kind,message from pending_notice limit 100")
  List<Notice> pending();

  @Delete("delete from pending_notice where event_key=#{key}")
  void delivered(String key);

  @Select(
      "select id,username,role,credit,blocked,consecutive_no_shows from accounts order by id"
          + " limit #{size} offset #{offset}")
  List<AccountPo> page(int size, long offset);

  @Select("select count(*) from accounts")
  long count();

  @Select(
      "<script>select id,username from accounts where id in <foreach collection='ids' item='id'"
          + " open='(' separator=',' close=')'>#{id}</foreach></script>")
  List<UserName> names(@Param("ids") List<Long> ids);
}
