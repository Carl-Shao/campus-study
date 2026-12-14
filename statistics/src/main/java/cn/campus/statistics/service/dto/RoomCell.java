package cn.campus.statistics.service.dto;

public record RoomCell(
    long slot, Room room, long occupiedSeconds, long capacitySeconds, double rate) {}
