package cn.campus.notification.service;

import cn.campus.core.common.dto.*;
import cn.campus.notification.bo.*;
import cn.campus.notification.dao.*;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.*;

@Service
public record NoticeService(NoticeDao dao) {
    public void deliver(Notice notice) {
        NoticeMessage message = NoticeMessage.from(notice);
        try {
            dao.insert(message);
        } catch (DuplicateKeyException alreadyDelivered) {
            /* 重投使用同一事件编号，按幂等成功处理。 */
        }
    }

    public List<Notice> forStudent(long id) {
        Inbox inbox = new Inbox(id);
        return dao.inbox(inbox).stream().map(NoticeMessage::view).toList();
    }
}
