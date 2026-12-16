package cn.campus.core.common.dto;

import java.time.LocalTime;

/**
 * 座位信息
 * @author Qi Shao
 * @date created in 2026/12/14
 */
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
    boolean roomEnabled,
    LocalTime openTime,
    LocalTime closeTime) {}
