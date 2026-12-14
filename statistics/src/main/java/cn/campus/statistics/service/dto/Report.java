package cn.campus.statistics.service.dto;

import java.util.List;

public record Report(List<SeatCell> heatmap, List<RoomCell> rooms, List<Violation> violations) {}
