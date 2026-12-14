package cn.campus.core.common.dto;

public record Seat(
    long id, String campus, String building, String floorName, String room, String label) {}
