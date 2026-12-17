package cn.campus.reservation.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.BookingState;
import cn.campus.core.common.dto.Notice;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.util.List;
import org.junit.jupiter.api.Test;

public class ReservationTest {

    private static final long SLOT = (1_700_000_000L / 3600) * 3600;

    @Test
    public void reserveTest() {
        long now = SLOT + 100;
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, now, 900);
        assertEquals(1L, r.id());
        assertEquals(2L, r.userId());
        assertEquals(3L, r.seatId());
        assertEquals(SLOT, r.slot());
        assertEquals(BookingState.RESERVED, r.state());
        assertNull(r.checkedAt());
        assertNull(r.leftAt());
        assertEquals(SLOT + 1000, r.deadline());

        Reservation nearEnd = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT + 3500, 900);
        assertEquals(SLOT + 3600, nearEnd.deadline());
    }

    @Test
    public void reserveInvalidSlotTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> Reservation.reserve(1L, 2L, 3L, SLOT + 1, SLOT, 900));
        assertEquals(Reason.INVALID_SLOT, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> Reservation.reserve(1L, 2L, 3L, SLOT, SLOT + 3600, 900));
        assertEquals(Reason.INVALID_SLOT, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                Reservation.reserve(
                                        1L, 2L, 3L, SLOT, SLOT - 8 * 24 * 3600, 900));
        assertEquals(Reason.INVALID_SLOT, ex.reason);
    }

    @Test
    public void ownershipTest() {
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT, 900);
        assertSame(r, r.requireOwner(2L));

        BusinessException ex = assertThrows(BusinessException.class, () -> r.requireOwner(9L));
        assertEquals(Reason.NOT_FOUND, ex.reason);
    }

    @Test
    public void checkInTest() {
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT, 900);
        Reservation checked = r.checkIn(SLOT + 10);
        assertEquals(BookingState.CHECKED_IN, checked.state());
        assertEquals(SLOT + 10, checked.checkedAt());
        assertNull(checked.leftAt());

        BusinessException ex = assertThrows(BusinessException.class, () -> r.checkIn(SLOT - 1));
        assertEquals(Reason.CHECK_IN_CLOSED, ex.reason);

        ex = assertThrows(BusinessException.class, () -> r.checkIn(r.deadline()));
        assertEquals(Reason.CHECK_IN_CLOSED, ex.reason);

        Reservation cancelled =
                new Reservation(
                        1L, 2L, 3L, SLOT, BookingState.CANCELLED, null, null, r.deadline());
        ex = assertThrows(BusinessException.class, () -> cancelled.checkIn(SLOT + 10));
        assertEquals(Reason.CHECK_IN_CLOSED, ex.reason);
    }

    @Test
    public void cancelTest() {
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT, 900);
        Reservation cancelled = r.cancel(SLOT + 10);
        assertEquals(BookingState.CANCELLED, cancelled.state());
        assertNull(cancelled.checkedAt());
        assertNull(cancelled.leftAt());

        BusinessException ex = assertThrows(BusinessException.class, () -> r.cancel(r.deadline()));
        assertEquals(Reason.CANNOT_CANCEL, ex.reason);

        Reservation checkedIn = r.checkIn(SLOT + 10);
        ex = assertThrows(BusinessException.class, () -> checkedIn.cancel(SLOT + 20));
        assertEquals(Reason.CANNOT_CANCEL, ex.reason);
    }

    @Test
    public void expireTest() {
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT, 900);
        assertSame(r, r.expire(r.deadline() - 1));

        Reservation expired = r.expire(r.deadline());
        assertEquals(BookingState.EXPIRED, expired.state());

        Reservation checkedIn = r.checkIn(SLOT + 10);
        assertSame(checkedIn, checkedIn.expire(r.deadline() + 100));
    }

    @Test
    public void leaveTest() {
        Reservation r = Reservation.reserve(1L, 2L, 3L, SLOT, SLOT, 900);
        Reservation checkedIn = r.checkIn(SLOT + 10);
        Reservation completed = checkedIn.leave(SLOT + 500);
        assertEquals(BookingState.COMPLETED, completed.state());
        assertEquals(SLOT + 10, completed.checkedAt());
        assertEquals(SLOT + 500, completed.leftAt());
        assertSame(completed, completed.leave(SLOT + 900));

        BusinessException ex = assertThrows(BusinessException.class, () -> r.leave(SLOT + 100));
        assertEquals(Reason.CANNOT_LEAVE, ex.reason);
    }

    @Test
    public void releasesSeatTest() {
        assertFalse(
                new Reservation(1L, 2L, 3L, SLOT, BookingState.RESERVED, null, null, SLOT + 900)
                        .releasesSeat());
        assertFalse(
                new Reservation(1L, 2L, 3L, SLOT, BookingState.CHECKED_IN, 1L, null, SLOT + 900)
                        .releasesSeat());
        assertTrue(
                new Reservation(1L, 2L, 3L, SLOT, BookingState.CANCELLED, null, null, SLOT + 900)
                        .releasesSeat());
        assertTrue(
                new Reservation(1L, 2L, 3L, SLOT, BookingState.EXPIRED, null, null, SLOT + 900)
                        .releasesSeat());
        assertTrue(
                new Reservation(1L, 2L, 3L, SLOT, BookingState.COMPLETED, 1L, 2L, SLOT + 900)
                        .releasesSeat());
    }

    @Test
    public void eventsAndNoticesTest() {
        Reservation r = Reservation.reserve(7L, 2L, 3L, SLOT, SLOT, 900);

        Notice reserved = r.reservedNotice();
        assertEquals("booking-7-RESERVED", reserved.eventKey());
        assertEquals(2L, reserved.userId());
        assertEquals("RESERVED", reserved.kind());
        assertEquals("预约成功 #7", reserved.message());

        DeliveryEvent reservedEvent = r.reservedEvent();
        assertEquals(7L, reservedEvent.bookingId());
        assertEquals(SLOT, reservedEvent.slot());
        assertFalse(reservedEvent.isPenalty());
        assertFalse(reservedEvent.isCheckIn());
        assertEquals(reserved, reservedEvent.notice());

        DeliveryEvent checkIn = r.checkInEvent();
        assertEquals("booking-7-CHECK_IN", checkIn.eventKey());
        assertEquals("CHECK_IN", checkIn.kind());
        assertEquals("签到成功 #7", checkIn.message());
        assertTrue(checkIn.isCheckIn());

        List<DeliveryEvent> expired = r.expiredEvents();
        assertEquals(2, expired.size());
        assertEquals("booking-7-EXPIRED", expired.get(0).eventKey());
        assertEquals("EXPIRED", expired.get(0).kind());
        assertEquals("超时未签到，座位已释放 #7", expired.get(0).message());
        assertEquals("booking-7-PENALTY", expired.get(1).eventKey());
        assertEquals("PENALTY", expired.get(1).kind());
        assertEquals("违约扣分 #7", expired.get(1).message());
        assertTrue(expired.get(1).isPenalty());

        List<Notice> notices = r.expiredNotices();
        assertEquals(2, notices.size());
        assertEquals("booking-7-EXPIRED", notices.get(0).eventKey());
        assertEquals("booking-7-PENALTY", notices.get(1).eventKey());
    }
}
