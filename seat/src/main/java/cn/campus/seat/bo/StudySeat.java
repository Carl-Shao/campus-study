package cn.campus.seat.bo;

import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.time.LocalTime;

/** 座位领域对象，维护座位状态不变量与维修状态迁移。 */
public record StudySeat(
        long id,
        String campus,
        String building,
        String floorName,
        String room,
        String label,
        long roomId,
        SeatType type,
        SeatStatus status,
        String seatCode,
        int lineNo,
        double posX,
        double posY,
        double rotation,
        String statusReason,
        boolean roomEnabled,
        LocalTime openTime,
        LocalTime closeTime) {

    public StudySeat {
        if (id <= 0) throw new BusinessException(Reason.INVALID_PARAMETER, "座位无效");
        if (status == null) throw new BusinessException(Reason.INVALID_PARAMETER, "座位状态不能为空");
    }

    public StudySeat maintenance(boolean enabled, String reason) {
        if (enabled) return withStatus(SeatStatus.MAINTENANCE, reason);
        if (status != SeatStatus.MAINTENANCE) return this;
        return withStatus(SeatStatus.FREE, null);
    }

    public Seat view() {
        return new Seat(
                id,
                campus,
                building,
                floorName,
                room,
                label,
                roomId,
                type,
                status,
                seatCode,
                lineNo,
                posX,
                posY,
                rotation,
                statusReason,
                roomEnabled,
                openTime,
                closeTime);
    }

    private StudySeat withStatus(SeatStatus nextStatus, String nextReason) {
        return new StudySeat(
                id,
                campus,
                building,
                floorName,
                room,
                label,
                roomId,
                type,
                nextStatus,
                seatCode,
                lineNo,
                posX,
                posY,
                rotation,
                nextReason,
                roomEnabled,
                openTime,
                closeTime);
    }
}
