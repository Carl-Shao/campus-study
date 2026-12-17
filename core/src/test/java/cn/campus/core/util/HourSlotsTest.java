package cn.campus.core.util;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.Test;

public class HourSlotsTest {

    @Test
    public void alignedTest() {
        assertTrue(HourSlots.aligned(0L));
        assertTrue(HourSlots.aligned(3600L));
        assertFalse(HourSlots.aligned(1L));
        assertFalse(HourSlots.aligned(-1L));
    }

    @Test
    public void endAndEndedTest() {
        assertEquals(7200L, HourSlots.end(3600L));
        assertTrue(HourSlots.ended(3600L, 7200L));
        assertTrue(HourSlots.ended(3600L, 9000L));
        assertFalse(HourSlots.ended(3600L, 7199L));
        assertFalse(HourSlots.ended(7200L, 7200L));
    }

    @Test
    public void bookableTest() {
        long now = 10800L;
        assertTrue(HourSlots.bookable(10800L, now));
        assertFalse(HourSlots.bookable(10801L, now));
        assertFalse(HourSlots.bookable(7200L, now));
        assertTrue(HourSlots.bookable(now + 7 * 24 * HourSlots.SECONDS, now));
        assertFalse(HourSlots.bookable(now + 7 * 24 * HourSlots.SECONDS + HourSlots.SECONDS, now));
    }

    @Test
    public void bookableBoundaryTest() {
        long now = 10800L;
        assertTrue(HourSlots.bookable(10800L, now));
        assertFalse(HourSlots.bookable(7200L, now));
        assertFalse(HourSlots.bookable(3600L, now));
    }

    @Test
    public void nextSevenDaysTest() {
        List<Long> slots = HourSlots.nextSevenDays(10000L);
        assertFalse(slots.isEmpty());
        assertEquals(7200L, slots.get(0));
        for (Long slot : slots) {
            assertTrue(HourSlots.aligned(slot));
        }
        assertTrue(slots.get(slots.size() - 1) <= 10000L + 7 * 24 * HourSlots.SECONDS);
    }
}
