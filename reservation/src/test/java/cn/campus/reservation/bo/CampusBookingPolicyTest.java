package cn.campus.reservation.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import org.junit.jupiter.api.Test;

public class CampusBookingPolicyTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private final CampusBookingPolicy policy = new CampusBookingPolicy();

    private Account account(boolean blocked) {
        return new Account(1L, "alice", Role.STUDENT, 100, blocked, 0);
    }

    private Seat seat(
            boolean roomEnabled,
            SeatStatus status,
            LocalTime openTime,
            LocalTime closeTime) {
        return new Seat(
                1L,
                "主校区",
                "图书馆",
                "1F",
                "101",
                "01",
                1L,
                SeatType.STANDARD,
                status,
                "LIB-101-01",
                1,
                1.0,
                2.0,
                0.0,
                null,
                roomEnabled,
                openTime,
                closeTime);
    }

    private long slotAt(int day, int hour) {
        return ZonedDateTime.of(2026, 12, day, hour, 0, 0, 0, ZONE).toEpochSecond();
    }

    @Test
    public void allowedTest() {
        long slot = slotAt(16, 10);
        policy.check(
                account(false),
                seat(true, SeatStatus.FREE, LocalTime.of(7, 0), LocalTime.of(22, 0)),
                slot);
    }

    @Test
    public void disabledSeatTest() {
        long slot = slotAt(16, 10);
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(false),
                                        seat(
                                                false,
                                                SeatStatus.FREE,
                                                LocalTime.of(7, 0),
                                                LocalTime.of(22, 0)),
                                        slot));
        assertEquals(Reason.SEAT_DISABLED, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(false),
                                        seat(
                                                true,
                                                SeatStatus.MAINTENANCE,
                                                LocalTime.of(7, 0),
                                                LocalTime.of(22, 0)),
                                        slot));
        assertEquals(Reason.SEAT_DISABLED, ex.reason);
    }

    @Test
    public void blockedAccountTest() {
        long slot = slotAt(16, 10);
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(true),
                                        seat(
                                                true,
                                                SeatStatus.FREE,
                                                LocalTime.of(7, 0),
                                                LocalTime.of(22, 0)),
                                        slot));
        assertEquals(Reason.BLACKLISTED, ex.reason);
    }

    @Test
    public void closedTimeTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(false),
                                        seat(
                                                true,
                                                SeatStatus.FREE,
                                                LocalTime.of(7, 0),
                                                LocalTime.of(22, 0)),
                                        slotAt(16, 22)));
        assertEquals(Reason.SEAT_CLOSED, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(false),
                                        seat(true, SeatStatus.FREE, null, null),
                                        slotAt(16, 10)));
        assertEquals(Reason.SEAT_CLOSED, ex.reason);
    }

    @Test
    public void overnightOpeningTest() {
        policy.check(
                account(false),
                seat(true, SeatStatus.FREE, LocalTime.of(22, 0), LocalTime.of(2, 0)),
                slotAt(16, 23));
        policy.check(
                account(false),
                seat(true, SeatStatus.FREE, LocalTime.of(22, 0), LocalTime.of(2, 0)),
                slotAt(17, 1));

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                policy.check(
                                        account(false),
                                        seat(
                                                true,
                                                SeatStatus.FREE,
                                                LocalTime.of(22, 0),
                                                LocalTime.of(2, 0)),
                                        slotAt(17, 2)));
        assertEquals(Reason.SEAT_CLOSED, ex.reason);
    }
}
