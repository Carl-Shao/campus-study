package cn.campus.seat.controller.vo;

public record CreateSeatVo(
    String campus, String building, String floorName, String room, String label) {
  public cn.campus.seat.bo.SeatAddress address() {
    return new cn.campus.seat.bo.SeatAddress(campus, building, floorName, room, label);
  }
}
