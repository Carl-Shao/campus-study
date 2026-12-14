package cn.campus.seat.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.seat.bo.*;
import cn.campus.seat.mapper.po.SeatPo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface SeatMapper {
  @Select("select * from seats order by campus,building,floor_name,room,label")
  List<SeatPo> list();

  @Select("select * from seats where id=#{id}")
  SeatPo get(long id);

  @Insert(
      "insert into seats(campus,building,floor_name,room,label)"
          + " values(#{campus},#{building},#{floorName},#{room},#{label})")
  void add(SeatAddress address);
}
