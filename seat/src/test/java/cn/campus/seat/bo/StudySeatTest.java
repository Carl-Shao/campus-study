package cn.campus.seat.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

public class StudySeatTest {

    private StudySeat seat(SeatStatus status) {
        return new StudySeat(
                1L,
                "主校区",
                "图书馆",
                "1F",
                "101",
                "01",
                1L,
                SeatType.POWER,
                status,
                "LIB-101-01",
                1,
                1.0,
                2.0,
                0.0,
                null,
                true,
                LocalTime.of(7, 0),
                LocalTime.of(22, 0));
    }

    @Test
    public void validAndViewTest() {
        StudySeat seat = seat(SeatStatus.FREE);
        assertEquals(1L, seat.id());
        assertEquals("主校区", seat.campus());

        Seat view = seat.view();
        assertEquals(1L, view.id());
        assertEquals("主校区", view.campus());
        assertEquals("图书馆", view.building());
        assertEquals("1F", view.floorName());
        assertEquals("101", view.room());
        assertEquals("01", view.label());
        assertEquals(1L, view.roomId());
        assertEquals(SeatType.POWER, view.type());
        assertEquals(SeatStatus.FREE, view.status());
        assertEquals("LIB-101-01", view.seatCode());
        assertEquals(1, view.lineNo());
        assertEquals(1.0, view.posX());
        assertEquals(2.0, view.posY());
        assertEquals(0.0, view.rotation());
        assertNull(view.statusReason());
        assertTrue(view.roomEnabled());
        assertEquals(LocalTime.of(7, 0), view.openTime());
        assertEquals(LocalTime.of(22, 0), view.closeTime());
    }

    @Test
    public void invalidTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                new StudySeat(
                                        0L,
                                        "主校区",
                                        "图书馆",
                                        "1F",
                                        "101",
                                        "01",
                                        1L,
                                        SeatType.POWER,
                                        SeatStatus.FREE,
                                        "LIB-101-01",
                                        1,
                                        1.0,
                                        2.0,
                                        0.0,
                                        null,
                                        true,
                                        LocalTime.of(7, 0),
                                        LocalTime.of(22, 0)));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex =
                assertThrows(
                        BusinessException.class,
                        () ->
                                new StudySeat(
                                        1L,
                                        "主校区",
                                        "图书馆",
                                        "1F",
                                        "101",
                                        "01",
                                        1L,
                                        SeatType.POWER,
                                        null,
                                        "LIB-101-01",
                                        1,
                                        1.0,
                                        2.0,
                                        0.0,
                                        null,
                                        true,
                                        LocalTime.of(7, 0),
                                        LocalTime.of(22, 0)));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void maintenanceTest() {
        StudySeat free = seat(SeatStatus.FREE);
        StudySeat maintained = free.maintenance(true, "座椅损坏");
        assertEquals(SeatStatus.MAINTENANCE, maintained.status());
        assertEquals("座椅损坏", maintained.statusReason());

        StudySeat released = maintained.maintenance(false, "ignored");
        assertEquals(SeatStatus.FREE, released.status());
        assertNull(released.statusReason());

        StudySeat unchanged = free.maintenance(false, "ignored");
        assertSame(free, unchanged);
    }
}
