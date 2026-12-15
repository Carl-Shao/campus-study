package cn.campus.core.common.dto;

public record Seat(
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
    boolean roomEnabled) {}
