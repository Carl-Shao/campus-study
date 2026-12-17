package cn.campus.notification.dao;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.util.RedisUtil;
import cn.campus.notification.NotificationTestApplication;
import cn.campus.notification.bo.Inbox;
import cn.campus.notification.bo.NoticeMessage;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = NotificationTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class NoticeDaoTest {

    @Autowired
    private NoticeDao dao;

    @MockBean
    private RedisUtil redisUtil;

    @Test
    public void insertAndInboxTest() {
        NoticeMessage first = new NoticeMessage("event-1", 1L, "RESERVED", "预约成功 #1");
        NoticeMessage second = new NoticeMessage("event-2", 1L, "PENALTY", "违约扣分 #2");
        NoticeMessage other = new NoticeMessage("event-3", 2L, "RESERVED", "预约成功 #3");
        dao.insert(first);
        dao.insert(second);
        dao.insert(other);

        List<NoticeMessage> inbox = dao.inbox(new Inbox(1L));
        assertEquals(2, inbox.size());
        assertTrue(inbox.contains(first));
        assertTrue(inbox.contains(second));

        List<NoticeMessage> otherInbox = dao.inbox(new Inbox(2L));
        assertEquals(1, otherInbox.size());
        assertEquals(other, otherInbox.get(0));
    }

    @Test
    public void duplicateEventTest() {
        dao.insert(new NoticeMessage("event-1", 1L, "RESERVED", "预约成功 #1"));
        assertThrows(
                DuplicateKeyException.class,
                () -> dao.insert(new NoticeMessage("event-1", 1L, "RESERVED", "重复")));
    }

    @Test
    public void domainConversionTest() {
        dao.insert(new NoticeMessage("event-1", 1L, "CHECK_IN", "签到成功 #1"));
        NoticeMessage message = dao.inbox(new Inbox(1L)).get(0);
        assertEquals("event-1", message.eventKey());
        assertEquals(1L, message.userId());
        assertEquals("CHECK_IN", message.kind());
        assertEquals("签到成功 #1", message.message());
        assertEquals(message, cn.campus.notification.mapper.po.NoticePo.class
                .cast(new cn.campus.notification.mapper.po.NoticePo(
                        message.eventKey(),
                        message.userId(),
                        message.kind(),
                        message.message()))
                .domain());
    }
}
