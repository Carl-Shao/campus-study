package cn.campus.statistics.service.dto;

import cn.campus.core.common.dto.Seat;

public record SeatCell(
    long slot, Seat seat, long occupiedSeconds, long capacitySeconds, double rate) {}
