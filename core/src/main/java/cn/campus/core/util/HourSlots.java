package cn.campus.core.util;

/**
 * 整点时段工具
 * @author Qi Shao
 * @date created in 2025/12/15
 *
 */
public final class HourSlots {
    private HourSlots() {}

    // 预约以一小时为一个整点时段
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
