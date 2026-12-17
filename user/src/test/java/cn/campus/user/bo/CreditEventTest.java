package cn.campus.user.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

public class CreditEventTest {

    @Test
    public void noShowAndCheckInTest() {
        CreditEvent noShow = CreditEvent.noShow(1L, "booking-42-PENALTY", null, 3600L);
        assertEquals(1L, noShow.userId());
        assertEquals(42L, noShow.bookingId());
        assertEquals(3600L, noShow.slot());
        assertEquals(CreditEvent.Kind.NO_SHOW, noShow.kind());

        CreditEvent checkIn = CreditEvent.checkIn(2L, "booking-7-CHECK_IN", 7L, 7200L);
        assertEquals(7L, checkIn.bookingId());
        assertEquals(CreditEvent.Kind.CHECK_IN, checkIn.kind());
    }

    @Test
    public void malformedKeyTest() {
        CreditEvent event = CreditEvent.noShow(1L, "other-key", null, 3600L);
        assertNull(event.bookingId());
        event = CreditEvent.noShow(1L, "booking-abc-KEY", null, 3600L);
        assertNull(event.bookingId());
        event = CreditEvent.noShow(1L, "booking-12", null, 3600L);
        assertNull(event.bookingId());
    }

    @Test
    public void invalidEventTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> new CreditEvent(" ", 1L, null, null, CreditEvent.Kind.CHECK_IN));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new CreditEvent("k", 0L, null, null, CreditEvent.Kind.CHECK_IN));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new CreditEvent("k", 1L, null, null, null));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        String tooLong = "x".repeat(129);
        ex = assertThrows(
                BusinessException.class,
                () -> new CreditEvent(tooLong, 1L, null, null, CreditEvent.Kind.CHECK_IN));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void orderTest() {
        CreditEvent e1 = new CreditEvent("b", 1L, 1L, 100L, CreditEvent.Kind.NO_SHOW);
        CreditEvent e2 = new CreditEvent("a", 1L, 1L, 100L, CreditEvent.Kind.NO_SHOW);
        CreditEvent e3 = new CreditEvent("c", 1L, null, null, CreditEvent.Kind.CHECK_IN);
        CreditEvent e4 = new CreditEvent("d", 1L, 2L, 100L, CreditEvent.Kind.NO_SHOW);

        List<CreditEvent> events = new ArrayList<>(List.of(e1, e2, e3, e4));
        Collections.sort(events, CreditEvent.ORDER);
        assertEquals(List.of(e3, e2, e1, e4), events);
    }
}
