package cn.campus.core.common.dto;

public record Booking(long id, long userId, long seatId, long slot, String state, Long checkedAt) {}
