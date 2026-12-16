package cn.campus.statistics.bo;

import cn.campus.core.util.HourSlots;

public record Usage(long occupiedSeconds, long capacitySeconds) {
    public double rate() {
        return capacitySeconds == 0 ? 0 : (double) occupiedSeconds / capacitySeconds;
    }

    public Usage plus(Usage other) {
        return new Usage(
                occupiedSeconds + other.occupiedSeconds, capacitySeconds + other.capacitySeconds);
    }

    public Usage addOccupied(Usage other) {
        return new Usage(occupiedSeconds + other.occupiedSeconds, capacitySeconds);
    }

    public static Usage hour(Long checkedAt, Long leftAt, long slot, long now) {
        long end = Math.max(slot, Math.min(now, slot + HourSlots.SECONDS));
        if (checkedAt == null) return new Usage(0, end - slot);
        long start = Math.max(checkedAt, slot);
        long stop = leftAt == null ? end : Math.min(end, leftAt);
        long occupied = Math.max(0, stop - start);
        return new Usage(occupied, end - slot);
    }
}
