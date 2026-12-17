package cn.campus.statistics.bo;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

public class UsageTest {

    @Test
    public void rateAndArithmeticTest() {
        assertEquals(0.0, new Usage(10, 0).rate());
        assertEquals(0.5, new Usage(10, 20).rate());

        Usage sum = new Usage(10, 20).plus(new Usage(15, 30));
        assertEquals(25, sum.occupiedSeconds());
        assertEquals(50, sum.capacitySeconds());

        Usage added = new Usage(10, 20).addOccupied(new Usage(15, 99));
        assertEquals(25, added.occupiedSeconds());
        assertEquals(20, added.capacitySeconds());
    }

    @Test
    public void hourWithoutCheckInTest() {
        Usage full = Usage.hour(null, null, 1000, 5000);
        assertEquals(0, full.occupiedSeconds());
        assertEquals(3600, full.capacitySeconds());

        Usage partial = Usage.hour(null, null, 1000, 2000);
        assertEquals(0, partial.occupiedSeconds());
        assertEquals(1000, partial.capacitySeconds());

        Usage future = Usage.hour(null, null, 1000, 500);
        assertEquals(0, future.occupiedSeconds());
        assertEquals(0, future.capacitySeconds());
    }

    @Test
    public void hourWithCheckInTest() {
        Usage within = Usage.hour(1200L, 2000L, 1000, 5000);
        assertEquals(800, within.occupiedSeconds());
        assertEquals(3600, within.capacitySeconds());

        Usage open = Usage.hour(1200L, null, 1000, 5000);
        assertEquals(3400, open.occupiedSeconds());
        assertEquals(3600, open.capacitySeconds());

        Usage early = Usage.hour(500L, 2000L, 1000, 5000);
        assertEquals(1000, early.occupiedSeconds());

        Usage late = Usage.hour(1200L, 9999L, 1000, 5000);
        assertEquals(3400, late.occupiedSeconds());

        Usage beforeCheckIn = Usage.hour(2000L, 1200L, 1000, 5000);
        assertEquals(0, beforeCheckIn.occupiedSeconds());
        assertEquals(3600, beforeCheckIn.capacitySeconds());

        Usage ongoing = Usage.hour(1500L, null, 1000, 2000);
        assertEquals(500, ongoing.occupiedSeconds());
        assertEquals(1000, ongoing.capacitySeconds());
    }
}
