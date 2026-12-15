package cn.campus.user.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.user.bo.*;
import cn.campus.user.mapper.po.AccountPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AccountMapper {
  @Insert("insert into accounts(username,password_hash,role) values(#{name},#{hash},#{role})")
  void create(String name, String hash, Role role);

  @Select("select password_hash from accounts where username=#{name}")
  String hash(String name);

  @Select("select id,username,role,credit,blocked from accounts where username=#{name}")
  AccountPo named(String name);

  @Select("select id,username,role,credit,blocked from accounts where id=#{id}")
  AccountPo get(long id);

  @Select("select id,username,role,credit,blocked from accounts where id=#{id} for update")
  AccountPo lock(long id);

  @Select("select count(*) from penalties where event_key=#{key}")
  int applied(String key);

  @Insert("insert into penalties(event_key,user_id) values(#{key},#{id})")
  void mark(String key, long id);

  @Update("update accounts set credit=#{credit},blocked=#{blocked} where id=#{id}")
  void save(long id, int credit, boolean blocked);

  @Insert(
      "insert into pending_notice(event_key,user_id,kind,message)"
          + " values(#{eventKey},#{userId},#{kind},#{message})")
  void enqueue(Notice n);

  @Select("select event_key,user_id,kind,message from pending_notice limit 100")
  List<Notice> pending();

  @Delete("delete from pending_notice where event_key=#{key}")
  void delivered(String key);

  @Select(
      "select id,username,role,credit,blocked from accounts order by id limit #{size} offset"
          + " #{offset}")
  List<AccountPo> page(int size, long offset);

  @Select("select count(*) from accounts")
  long count();

  @Select(
      "<script>select id,username from accounts where id in <foreach collection='ids' item='id'"
          + " open='(' separator=',' close=')'>#{id}</foreach></script>")
  List<UserName> names(@Param("ids") List<Long> ids);
}
