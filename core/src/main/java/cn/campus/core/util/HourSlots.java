package cn.campus.core.util;

public final class HourSlots {
    private HourSlots() {}

    public static final long SECONDS = 3600;

    public static boolean aligned(long epochSeconds) {
        return epochSeconds % SECONDS == 0;
    }

    public static long end(long slot) {
        return Math.addExact(slot, SECONDS);
    }

    public static boolean ended(long slot, long now) {
        return slot <= now - SECONDS;
    }

    public static boolean bookable(long slot, long now) {
        return aligned(slot) && !ended(slot, now) && slot <= now + 7 * 24 * SECONDS;
    }

    public static java.util.List<Long> nextSevenDays(long now) {
        long first = Math.floorDiv(now, SECONDS) * SECONDS;
        return java.util.stream.LongStream.iterate(first, s -> s <= now + 7 * 24 * SECONDS, s -> end(s))
                .boxed()
                .toList();
    }
}
