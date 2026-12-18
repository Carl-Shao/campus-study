package cn.campus.reservation.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.PageResult;
import cn.campus.core.common.Result;
import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.Booking;
import cn.campus.core.common.dto.BookingState;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import cn.campus.core.util.RedisUtil;
import cn.campus.reservation.ReservationTestApplication;
import cn.campus.reservation.bo.DeliveryEvent;
import cn.campus.reservation.bo.Reservation;
import cn.campus.reservation.dao.ReservationDao;
import feign.FeignException;
import feign.Request;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = ReservationTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class ReservationServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private ReservationService service;

    @Autowired
    private ReservationDao dao;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private UserClient users;

    @MockBean
    private SeatClient seats;

    @MockBean
    private NoticeClient noticeClient;

    @MockBean
    private RedisUtil cache;

    private long slot;
    private long now;

    @BeforeEach
    public void setUp() {
        now = Instant.now().getEpochSecond();
        slot = (now / 3600) * 3600;
        when(users.account(1L))
                .thenReturn(
                        Result.ok(new Account(1L, "alice", Role.STUDENT, 100, false, 0)));
        when(seats.seat(10L)).thenReturn(Result.ok(seat(10L, SeatStatus.FREE, true)));
    }

    private Seat seat(long id, SeatStatus status, boolean enabled) {
        return seatAt(id, status, enabled, slot);
    }

    private Seat seatAt(long id, SeatStatus status, boolean enabled, long at) {
        int hour = Instant.ofEpochSecond(at).atZone(ZONE).getHour();
        LocalTime open = LocalTime.of(hour, 0);
        LocalTime close = hour == 23 ? LocalTime.MIDNIGHT : LocalTime.of(hour + 1, 0);
        return new Seat(
                id,
                "主校区",
                "图书馆",
                "1F",
                "101",
                "01",
                1L,
                SeatType.STANDARD,
                status,
                "LIB-101-" + id,
                1,
                1.0,
                2.0,
                0.0,
                null,
                enabled,
                open,
                close);
    }

    @Test
    public void createTest() {
        Reservation r = service.create(1L, 10L, slot);
        assertTrue(r.id() > 0);
        assertEquals(1L, r.userId());
        assertEquals(10L, r.seatId());
        assertEquals(slot, r.slot());
        assertEquals(BookingState.RESERVED, r.state());
        assertNotNull(dao.lock(r.id()));
        assertEquals(1, jdbc.queryForObject("select count(*) from claims", Integer.class));
        verify(cache).invalidateAfterCommit("campus:reservation:occupied:" + slot);

        List<DeliveryEvent> pending = dao.pending();
        assertEquals(1, pending.size());
        assertEquals("booking-" + r.id() + "-RESERVED", pending.get(0).eventKey());
        assertEquals(1L, pending.get(0).userId());
    }

    @Test
    public void createUsesConfiguredGraceSecondsTest() {
        jdbc.update("update booking_config set grace_seconds=300 where id=1");
        long futureSlot = slot + 3600;
        when(seats.seat(10L))
                .thenReturn(Result.ok(seatAt(10L, SeatStatus.FREE, true, futureSlot)));

        Reservation r = service.create(1L, 10L, futureSlot);

        assertEquals(futureSlot + 300, r.deadline());
    }

    @Test
    public void updateGraceSecondsDoesNotChangeExistingDeadlineTest() {
        Reservation r = service.create(1L, 10L, slot);
        long deadline = r.deadline();

        service.updateGraceSeconds(300);

        assertEquals(deadline, dao.lock(r.id()).deadline());
    }

    @Test
    public void updateInvalidGraceSecondsTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.updateGraceSeconds(0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(BusinessException.class, () -> service.updateGraceSeconds(3601));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void createDuplicateTest() {
        service.create(1L, 10L, slot);

        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.create(1L, 10L, slot));
        assertEquals(Reason.SLOT_TAKEN, ex.reason);
    }

    @Test
    public void createInvalidSlotTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.create(1L, 10L, slot + 1));
        assertEquals(Reason.INVALID_SLOT, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () -> service.create(1L, 10L, slot + 8 * 24 * 3600L));
        assertEquals(Reason.INVALID_SLOT, ex.reason);
    }

    @Test
    public void createSeatNotFoundTest() {
        Request request =
                Request.create(
                        Request.HttpMethod.GET,
                        "http://localhost/internal/seats/999",
                        Map.of(),
                        null,
                        java.nio.charset.StandardCharsets.UTF_8);
        when(seats.seat(999L))
                .thenThrow(new FeignException.NotFound("not found", request, null, Map.of()));

        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.create(1L, 999L, slot));
        assertEquals(Reason.SEAT_NOT_FOUND, ex.reason);
    }

    @Test
    public void createPolicyFailureTest() {
        when(users.account(2L))
                .thenReturn(
                        Result.ok(new Account(2L, "bob", Role.STUDENT, 100, true, 0)));
        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.create(2L, 10L, slot));
        assertEquals(Reason.BLACKLISTED, ex.reason);

        when(seats.seat(11L)).thenReturn(Result.ok(seat(11L, SeatStatus.MAINTENANCE, true)));
        ex = assertThrows(BusinessException.class, () -> service.create(1L, 11L, slot));
        assertEquals(Reason.SEAT_DISABLED, ex.reason);
    }

    @Test
    public void checkInAndLeaveTest() {
        Reservation r = service.create(1L, 10L, slot);

        Reservation checkedIn = service.checkIn(r.id(), 1L);
        assertEquals(BookingState.CHECKED_IN, checkedIn.state());
        assertNotNull(checkedIn.checkedAt());
        assertEquals(BookingState.CHECKED_IN, dao.lock(r.id()).state());
        assertTrue(
                dao.pending().stream()
                        .anyMatch(e -> ("booking-" + r.id() + "-CHECK_IN").equals(e.eventKey())));

        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.leave(r.id(), 2L));
        assertEquals(Reason.NOT_FOUND, ex.reason);

        Reservation completed = service.leave(r.id(), 1L);
        assertEquals(BookingState.COMPLETED, completed.state());
        assertNotNull(completed.leftAt());
        assertEquals(0, jdbc.queryForObject("select count(*) from claims", Integer.class));
    }

    @Test
    public void cancelTest() {
        Reservation r = service.create(1L, 10L, slot);
        Reservation cancelled = service.cancel(r.id(), 1L);
        assertEquals(BookingState.CANCELLED, cancelled.state());
        assertEquals(0, jdbc.queryForObject("select count(*) from claims", Integer.class));

        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.cancel(999L, 1L));
        assertEquals(Reason.NOT_FOUND, ex.reason);
    }

    @Test
    public void expireTest() {
        Reservation r =
                new Reservation(
                        50L,
                        1L,
                        10L,
                        slot - 3600,
                        BookingState.RESERVED,
                        null,
                        null,
                        now - 10);
        dao.insert(r);

        service.expire(50L);

        Reservation expired = dao.lock(50L);
        assertEquals(BookingState.EXPIRED, expired.state());
        assertEquals(0, jdbc.queryForObject("select count(*) from claims", Integer.class));
        List<DeliveryEvent> pending = dao.pending();
        assertTrue(pending.stream().anyMatch(e -> "booking-50-EXPIRED".equals(e.eventKey())));
        assertTrue(pending.stream().anyMatch(e -> "booking-50-PENALTY".equals(e.eventKey())));

        service.expire(50L);
        assertEquals(2, dao.pending().size());
        service.expire(999L);
        assertEquals(2, dao.pending().size());
    }

    @Test
    public void expireNotDueTest() {
        Reservation r = service.create(1L, 10L, slot);
        service.expire(r.id());
        assertEquals(BookingState.RESERVED, dao.lock(r.id()).state());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void mineWindowAndOccupiedTest() {
        Reservation r = service.create(1L, 10L, slot);

        PageResult<Booking> mine = service.mine(1L, 1, 10);
        assertEquals(1, mine.total());
        assertEquals(r.id(), mine.items().get(0).id());

        List<Booking> window = service.window(slot, slot + 3600);
        assertEquals(1, window.size());
        assertEquals(r.id(), window.get(0).id());

        when(cache.list(eq("campus:reservation:occupied:" + slot), eq(Long.class), any(Supplier.class)))
                .thenAnswer(invocation -> ((Supplier<List<Long>>) invocation.getArgument(2)).get());
        assertEquals(List.of(10L), service.occupied(slot));

        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.occupied(slot + 1));
        assertEquals(Reason.INVALID_SLOT, ex.reason);
    }
}
