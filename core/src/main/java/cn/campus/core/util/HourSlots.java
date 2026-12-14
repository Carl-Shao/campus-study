package cn.campus.core.util;

public final class HourSlots {
  private HourSlots() {}

  public static final long SECONDS = 3600;

  public static boolean aligned(long epochSeconds) {
    return epochSeconds % SECONDS == 0;
  }
}
