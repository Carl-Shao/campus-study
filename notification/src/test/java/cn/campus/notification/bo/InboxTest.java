package cn.campus.notification.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import org.junit.jupiter.api.Test;

public class InboxTest {

    @Test
    public void validAndContainsTest() {
        Inbox inbox = new Inbox(1L);
        assertEquals(1L, inbox.owner());
        assertTrue(inbox.contains(new NoticeMessage("event-1", 1L, "RESERVED", "预约成功")));
        assertFalse(inbox.contains(new NoticeMessage("event-1", 2L, "RESERVED", "预约成功")));
        assertFalse(inbox.contains(null));
    }

    @Test
    public void invalidOwnerTest() {
        BusinessException ex = assertThrows(BusinessException.class, () -> new Inbox(0L));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(BusinessException.class, () -> new Inbox(-1L));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }
}
