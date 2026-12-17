package cn.campus.notification.service;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Notice;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import cn.campus.core.util.RedisUtil;
import cn.campus.notification.NotificationTestApplication;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = NotificationTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class NoticeServiceTest {

    @Autowired
    private NoticeService service;

    @MockBean
    private RedisUtil redisUtil;

    @Test
    public void deliverAndInboxTest() {
        Notice first = new Notice("event-1", 1L, "RESERVED", "预约成功 #1");
        Notice second = new Notice("event-2", 1L, "CHECK_IN", "签到成功 #2");
        Notice other = new Notice("event-3", 2L, "RESERVED", "预约成功 #3");
        service.deliver(first);
        service.deliver(second);
        service.deliver(other);

        List<Notice> mine = service.forStudent(1L);
        assertEquals(2, mine.size());
        assertTrue(mine.contains(first));
        assertTrue(mine.contains(second));

        List<Notice> otherInbox = service.forStudent(2L);
        assertEquals(1, otherInbox.size());
        assertEquals(other, otherInbox.get(0));

        assertTrue(service.forStudent(999L).isEmpty());
    }

    @Test
    public void duplicateDeliveryIsIdempotentTest() {
        Notice notice = new Notice("event-1", 1L, "RESERVED", "预约成功 #1");
        service.deliver(notice);
        service.deliver(notice);

        assertEquals(1, service.forStudent(1L).size());
    }

    @Test
    public void invalidNoticeTest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> service.deliver(null));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> service.deliver(new Notice("", 1L, "RESERVED", "预约成功")));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> service.deliver(new Notice("event-1", 0L, "RESERVED", "预约成功")));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> service.deliver(new Notice("event-1", 1L, "RESERVED", " ")));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void invalidStudentTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.forStudent(0L));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }
}
