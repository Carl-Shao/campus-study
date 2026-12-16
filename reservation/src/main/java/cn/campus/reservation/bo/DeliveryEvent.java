package cn.campus.reservation.bo;

import cn.campus.core.common.dto.Notice;

/** 预约待投递事件，携带预约 ID 和时段供下游按业务顺序处理。 */
public record DeliveryEvent(
        String eventKey,
        long userId,
        String kind,
        String message,
        Long bookingId,
        Long slot) {
    public Notice notice() {
        return new Notice(eventKey, userId, kind, message);
    }

    public boolean isPenalty() {
        return "PENALTY".equals(kind);
    }

    public boolean isCheckIn() {
        return "CHECK_IN".equals(kind);
    }
}
