package cn.campus.statistics.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.client.BookingClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.Result;
import cn.campus.core.common.dto.Booking;
import cn.campus.core.common.dto.BookingState;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.common.dto.UserName;
import cn.campus.core.util.RedisUtil;
import cn.campus.statistics.StatisticsTestApplication;
import cn.campus.statistics.service.dto.Report;
import cn.campus.statistics.service.dto.RoomCell;
import cn.campus.statistics.service.dto.SeatCell;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = StatisticsTestApplication.class)
@ActiveProfiles("test")
public class StatisticsServiceTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private StatisticsService service;

    @MockBean
    private SeatClient seats;

    @MockBean
    private BookingClient bookings;

    @MockBean
    private UserClient users;

    @MockBean
    private RedisUtil redisUtil;

    private long from;
    private long slot1;
    private long slot2;
    private long to;

    @BeforeEach
    public void setUp() {
        from = ZonedDateTime.of(2020, 1, 1, 8, 0, 0, 0, ZONE).toEpochSecond();
        slot1 = from;
        slot2 = from + 3600;
        to = from + 7200;
    }

    private Seat seat(long id, String room, boolean enabled, SeatStatus status) {
        return new Seat(
                id,
                "主校区",
                "图书馆",
                "1F",
                room,
                String.format("%02d", id),
                "101".equals(room) ? 1L : 2L,
                SeatType.STANDARD,
                status,
                "LIB-" + room + "-" + id,
                1,
                1.0 * id,
                2.0,
                0.0,
                null,
                enabled,
                LocalTime.of(7, 0),
                LocalTime.of(22, 0));
    }

    private SeatCell cell(Report report, long slot, long seatId) {
        return report.heatmap().stream()
                .filter(c -> c.slot() == slot && c.seat().id() == seatId)
                .findFirst()
                .orElseThrow();
    }

    private RoomCell roomCell(Report report, long slot, String room) {
        return report.rooms().stream()
                .filter(c -> c.slot() == slot && room.equals(c.room().room()))
                .findFirst()
                .orElseThrow();
    }

    @Test
    public void invalidRangeTest() {
        assertBadRequest(-3600L, to);
        assertBadRequest(from + 1, to);
        assertBadRequest(from, to + 1);
        assertBadRequest(from, from);
        assertBadRequest(from, from - 3600);
        assertBadRequest(from, from + 7 * 24 * 3600 + 3600);

        verifyNoInteractions(seats, bookings, users);
    }

    private void assertBadRequest(long f, long t) {
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> service.report(f, t));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    public void reportTest() {
        Seat s1 = seat(1L, "101", true, SeatStatus.FREE);
        Seat s2 = seat(2L, "101", true, SeatStatus.FREE);
        Seat s3 = seat(3L, "102", true, SeatStatus.MAINTENANCE);
        when(seats.list()).thenReturn(Result.ok(List.of(s1, s2, s3)));

        List<Booking> window =
                List.of(
                        new Booking(
                                1L, 10L, 1L, slot1, BookingState.CHECKED_IN, slot1 + 600, slot1 + 1800, slot1 + 900),
                        new Booking(
                                2L, 20L, 1L, slot1, BookingState.COMPLETED, slot1 + 1200, slot1 + 2400, slot1 + 900),
                        new Booking(
                                3L, 20L, 2L, slot2, BookingState.CHECKED_IN, slot2 + 300, null, slot2 + 900),
                        new Booking(
                                4L, 10L, 2L, slot1, BookingState.EXPIRED, null, null, slot1 + 900),
                        new Booking(
                                5L, 20L, 3L, slot1, BookingState.EXPIRED, null, null, slot1 + 900),
                        new Booking(
                                6L, 20L, 1L, slot2, BookingState.EXPIRED, null, null, slot2 + 900),
                        new Booking(
                                7L, 30L, 1L, slot1, BookingState.RESERVED, null, null, slot1 + 900));
        when(bookings.window(from, to)).thenReturn(Result.ok(window));
        when(users.names(anyList()))
                .thenReturn(Result.ok(List.of(new UserName(10L, "alice"), new UserName(20L, "bob"))));

        Report report = service.report(from, to);

        assertEquals(6, report.heatmap().size());
        assertEquals(4, report.rooms().size());

        SeatCell s1Slot1 = cell(report, slot1, 1L);
        assertEquals(2400, s1Slot1.occupiedSeconds());
        assertEquals(3600, s1Slot1.capacitySeconds());
        assertEquals(2400.0 / 3600, s1Slot1.rate());

        SeatCell s2Slot1 = cell(report, slot1, 2L);
        assertEquals(0, s2Slot1.occupiedSeconds());
        assertEquals(3600, s2Slot1.capacitySeconds());

        SeatCell s3Slot1 = cell(report, slot1, 3L);
        assertEquals(0, s3Slot1.occupiedSeconds());
        assertEquals(0, s3Slot1.capacitySeconds());
        assertEquals(0.0, s3Slot1.rate());

        SeatCell s2Slot2 = cell(report, slot2, 2L);
        assertEquals(3300, s2Slot2.occupiedSeconds());
        assertEquals(3600, s2Slot2.capacitySeconds());

        RoomCell room101Slot1 = roomCell(report, slot1, "101");
        assertEquals(2400, room101Slot1.occupiedSeconds());
        assertEquals(7200, room101Slot1.capacitySeconds());

        RoomCell room102Slot1 = roomCell(report, slot1, "102");
        assertEquals(0, room102Slot1.occupiedSeconds());
        assertEquals(0, room102Slot1.capacitySeconds());

        assertEquals(2, report.violations().size());
        assertEquals(20L, report.violations().get(0).userId());
        assertEquals("bob", report.violations().get(0).username());
        assertEquals(2, report.violations().get(0).count());
        assertEquals(10L, report.violations().get(1).userId());
        assertEquals("alice", report.violations().get(1).username());
        assertEquals(1, report.violations().get(1).count());

        verify(bookings).window(from, to);
        verify(users).names(anyList());
    }

    @Test
    public void reportWithoutViolationsTest() {
        Seat s1 = seat(1L, "101", false, SeatStatus.FREE);
        when(seats.list()).thenReturn(Result.ok(List.of(s1)));
        when(bookings.window(from, to)).thenReturn(Result.ok(List.of()));

        Report report = service.report(from, to);

        assertEquals(2, report.heatmap().size());
        assertEquals(2, report.rooms().size());
        assertTrue(report.violations().isEmpty());
        SeatCell cell = cell(report, slot1, 1L);
        assertEquals(0, cell.occupiedSeconds());
        assertEquals(0, cell.capacitySeconds());
        verify(users, never()).names(anyList());
    }
}
