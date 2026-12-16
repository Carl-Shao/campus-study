package cn.campus.notification.dao;

import cn.campus.notification.bo.*;
import cn.campus.notification.mapper.*;
import cn.campus.notification.mapper.po.NoticePo;
import java.util.*;
import org.springframework.stereotype.*;

@Component
public final class NoticeDao {
    private final NoticeMapper db;

    public NoticeDao(NoticeMapper db) {
        this.db = db;
    }

    public void insert(NoticeMessage notice) {
        db.add(notice);
    }

    public List<NoticeMessage> inbox(Inbox inbox) {
        return db.inbox(inbox).stream().map(NoticePo::domain).toList();
    }
}
