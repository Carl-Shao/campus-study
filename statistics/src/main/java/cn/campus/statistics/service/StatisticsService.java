package cn.campus.statistics.service;

import cn.campus.core.client.*;
import cn.campus.core.common.dto.*;
import cn.campus.core.util.HourSlots;
import cn.campus.statistics.bo.*;
import cn.campus.statistics.service.dto.*;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public record StatisticsService(SeatClient seats, BookingClient bookings, UserClient users) {

    private record Key(long slot, long seatId) {}

    public Report report(long from, long to) {
        if (from < 0
                || !HourSlots.aligned(from)
                || !HourSlots.aligned(to)
                || to <= from
                || to - from > 7 * 24 * HourSlots.SECONDS)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "查询区间须为整点，最多七天");
        List<Seat> catalog = seats.list().data();
        long now = java.time.Instant.now().getEpochSecond();
        Map<Key, Usage> usages = new HashMap<>();
        Map<Long, Long> violations = new HashMap<>();
        for (Booking b : bookings.window(from, to).data()) {
            if (b.checkedAt() != null) {
                Usage u = Usage.hour(b.checkedAt(), b.leftAt(), b.slot(), now);
                usages.merge(new Key(b.slot(), b.seatId()), u, Usage::addOccupied);
            }
            if (b.state() == BookingState.EXPIRED) violations.merge(b.userId(), 1L, Long::sum);
        }
        List<SeatCell> cells = new ArrayList<>();
        List<RoomCell> rooms = new ArrayList<>();
        for (long slot = from; slot < to; slot += HourSlots.SECONDS) {
            Map<Room, Usage> sums = new LinkedHashMap<>();
            for (Seat seat : catalog) {
                Usage u;
                if (!seat.roomEnabled() || seat.status() == SeatStatus.MAINTENANCE) {
                    u = new Usage(0, 0);
                } else {
                    u = usages.get(new Key(slot, seat.id()));
                    if (u == null) u = Usage.hour(null, null, slot, now);
                }
                cells.add(new SeatCell(slot, seat, u.occupiedSeconds(), u.capacitySeconds(), u.rate()));
                sums.merge(
                        new Room(seat.campus(), seat.building(), seat.floorName(), seat.room()),
                        u,
                        Usage::plus);
            }
            for (var e : sums.entrySet()) {
                Usage u = e.getValue();
                rooms.add(
                        new RoomCell(slot, e.getKey(), u.occupiedSeconds(), u.capacitySeconds(), u.rate()));
            }
        }
        Map<Long, String> names = new HashMap<>();
        if (!violations.isEmpty())
            for (UserName user : users.names(List.copyOf(violations.keySet())).data())
                names.put(user.id(), user.username());
        var ranking =
                violations.entrySet().stream()
                        .map(e -> new Violation(e.getKey(), names.get(e.getKey()), e.getValue()))
                        .sorted(
                                Comparator.comparingLong(Violation::count)
                                        .reversed()
                                        .thenComparingLong(Violation::userId))
                        .toList();
        return new Report(cells, rooms, ranking);
    }
}
