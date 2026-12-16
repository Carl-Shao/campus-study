package cn.campus.user.bo;

import cn.campus.core.exception.*;
import java.util.*;

/** 账号信用事件：成功签到或超时违约。 */
public record CreditEvent(
        String eventKey, long userId, Long bookingId, Long slot, Kind kind) {
    public static final Comparator<CreditEvent> ORDER =
            Comparator.comparing((CreditEvent e) -> e.slot() == null ? Long.MIN_VALUE : e.slot())
                    .thenComparing(
                            e -> e.bookingId() == null ? Long.MIN_VALUE : e.bookingId())
                    .thenComparing(CreditEvent::eventKey);

    public enum Kind {
        CHECK_IN,
        NO_SHOW
    }

    public CreditEvent {
        if (eventKey == null || eventKey.isBlank() || eventKey.length() > 128)
            throw new BusinessException(Reason.INVALID_PARAMETER, "事件编号不能为空且不超过 128 字符");
        if (userId <= 0) throw new BusinessException(Reason.INVALID_PARAMETER, "用户无效");
        if (kind == null) throw new BusinessException(Reason.INVALID_PARAMETER, "事件类型不能为空");
    }

    public static CreditEvent noShow(long userId, String eventKey, Long bookingId, Long slot) {
        return new CreditEvent(
                eventKey, userId, resolveBookingId(eventKey, bookingId), slot, Kind.NO_SHOW);
    }

    public static CreditEvent checkIn(long userId, String eventKey, Long bookingId, Long slot) {
        return new CreditEvent(
                eventKey, userId, resolveBookingId(eventKey, bookingId), slot, Kind.CHECK_IN);
    }

    private static Long resolveBookingId(String key, Long bookingId) {
        if (bookingId != null || key == null || !key.startsWith("booking-")) return bookingId;
        int end = key.indexOf('-', 8);
        if (end < 0) return null;
        try {
            return Long.parseLong(key.substring(8, end));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }
}
