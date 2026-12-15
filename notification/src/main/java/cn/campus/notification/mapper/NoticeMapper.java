package cn.campus.notification.mapper;

import cn.campus.core.common.dto.*;
import cn.campus.notification.bo.*;
import cn.campus.notification.mapper.po.NoticePo;
import java.util.List;
import org.apache.ibatis.annotations.*;

@Mapper
public interface NoticeMapper {
    @Insert(
            "insert into notices(event_key,user_id,kind,message)"
                    + " values(#{eventKey},#{userId},#{kind},#{message})")
    void add(Notice n);

    @Select(
            "select event_key,user_id,kind,message from notices where user_id=#{owner} order by"
                    + " created_at desc,event_key")
    List<NoticePo> inbox(Inbox inbox);
}
