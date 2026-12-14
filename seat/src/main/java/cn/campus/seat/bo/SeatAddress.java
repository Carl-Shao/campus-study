package cn.campus.seat.bo;

public record SeatAddress(
    String campus, String building, String floorName, String room, String label) {
  public boolean valid() {
    return java.util.stream.Stream.of(campus, building, floorName, room, label)
        .allMatch(p -> p != null && !p.isBlank() && p.length() <= 80 && p.equals(p.strip()));
  }
}
