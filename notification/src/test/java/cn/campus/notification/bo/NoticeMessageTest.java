package cn.campus.notification.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Notice;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import org.junit.jupiter.api.Test;

public class NoticeMessageTest {

    @Test
    public void validAndViewTest() {
        NoticeMessage message = new NoticeMessage("event-1", 1L, "RESERVED", "预约成功");
        assertEquals("event-1", message.eventKey());
        assertEquals(1L, message.userId());
        assertEquals("RESERVED", message.kind());
        assertEquals("预约成功", message.message());

        Notice view = message.view();
        assertEquals("event-1", view.eventKey());
        assertEquals(1L, view.userId());
        assertEquals("RESERVED", view.kind());
        assertEquals("预约成功", view.message());
    }

    @Test
    public void fromTest() {
        Notice notice = new Notice("event-1", 2L, "PENALTY", "违约扣分");
        NoticeMessage message = NoticeMessage.from(notice);
        assertEquals("event-1", message.eventKey());
        assertEquals(2L, message.userId());
        assertEquals("PENALTY", message.kind());
        assertEquals("违约扣分", message.message());

        BusinessException ex =
                assertThrows(BusinessException.class, () -> NoticeMessage.from(null));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void sameEventTest() {
        NoticeMessage message = new NoticeMessage("event-1", 1L, "RESERVED", "预约成功");
        assertTrue(
                message.sameEventAs(
                        new NoticeMessage("event-1", 2L, "PENALTY", "违约扣分")));
        assertFalse(
                message.sameEventAs(
                        new NoticeMessage("event-2", 1L, "RESERVED", "预约成功")));
        assertFalse(message.sameEventAs(null));
    }

    @Test
    public void invalidTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage(null, 1L, "RESERVED", "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage(" ", 1L, "RESERVED", "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("x".repeat(129), 1L, "RESERVED", "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("event-1", 0L, "RESERVED", "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("event-1", 1L, null, "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("event-1", 1L, "x".repeat(33), "预约成功"));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("event-1", 1L, "RESERVED", null));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> new NoticeMessage("event-1", 1L, "RESERVED", "x".repeat(501)));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }
}
