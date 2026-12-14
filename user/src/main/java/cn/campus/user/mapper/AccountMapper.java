package cn.campus.user.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.user.bo.*;
import cn.campus.user.mapper.po.AccountPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountMapper {
  @Insert("insert into accounts(username,password_hash,role) values(#{name},#{hash},#{role})")
  void create(String name, String hash, String role);

  @Select("select password_hash from accounts where username=#{name}")
  String hash(String name);

  @Select("select id,username,role,credit,blocked from accounts where username=#{name}")
  AccountPo named(String name);

  @Select("select id,username,role,credit,blocked from accounts where id=#{id}")
  AccountPo get(long id);

  @Select("select id,username,role,credit,blocked from accounts where id=#{id} for update")
  AccountPo lock(long id);

  @Insert("insert into sessions values(#{token},#{uid},#{expires})")
  void session(String token, long uid, long expires);

  @Select(
      "select a.id,a.role from sessions s join accounts a on a.id=s.user_id where token=#{token}"
          + " and expires>#{now}")
  Identity identify(String token, long now);

  @Select("select count(*) from penalties where event_key=#{key}")
  int applied(String key);

  @Insert("insert into penalties values(#{key},#{id})")
  void mark(String key, long id);

  @Update("update accounts set credit=#{credit},blocked=#{blocked} where id=#{id}")
  void save(long id, int credit, boolean blocked);

  @Insert("insert into pending_notice values(#{eventKey},#{userId},#{kind},#{message})")
  void enqueue(Notice n);

  @Select("select * from pending_notice limit 100")
  List<Notice> pending();

  @Delete("delete from pending_notice where event_key=#{key}")
  void delivered(String key);
}
