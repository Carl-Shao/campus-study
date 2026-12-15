package cn.campus.notification.dao;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.notification.mapper.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@Component
public final class NoticeDao {
    private final NoticeMapper db;

    public NoticeDao(NoticeMapper db) {
        this.db = db;
    }

    public void saveOnce(Notice notice) {
        try {
            db.add(notice);
        } catch (org.springframework.dao.DuplicateKeyException alreadyDelivered) {
            /* 重投使用同一事件编号。 */
        }
    }

    public List<Notice> inbox(cn.campus.notification.bo.Inbox inbox) {
        return db.inbox(inbox).stream().map(cn.campus.notification.mapper.po.NoticePo::view).toList();
    }
}
