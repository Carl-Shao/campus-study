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

    public static Usage hour(Long checkedAt, long slot, long now) {
        long end = Math.max(slot, Math.min(now, slot + HourSlots.SECONDS));
        // TODO(练习): 接入提前离座时间后修改占用区间。
        long occupied = checkedAt == null ? 0 : Math.max(0, end - Math.max(checkedAt, slot));
        return new Usage(occupied, end - slot);
    }
}
