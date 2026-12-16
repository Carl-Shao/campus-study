package cn.campus.core.common.dto;

/**
 * 预约摘要
 * @author Qi Shao
 * @date created in 2026/12/14
 */
public record Booking(
    long id,
    long userId,
    long seatId,
    long slot,
    BookingState state,
    Long checkedAt,
    Long leftAt,
    long deadline) {}
