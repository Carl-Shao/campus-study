package cn.campus.reservation.dao;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.Booking;
import cn.campus.core.common.dto.BookingState;
import cn.campus.core.util.RedisUtil;
import cn.campus.reservation.ReservationTestApplication;
import cn.campus.reservation.bo.DeliveryEvent;
import cn.campus.reservation.bo.Reservation;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = ReservationTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class ReservationDaoTest {

    private static final long SLOT = (1_700_000_000L / 3600) * 3600;

    @Autowired
    private ReservationDao dao;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private RedisUtil cache;

    private Reservation reservation(
            long id, long userId, long seatId, long slot, BookingState state) {
        return new Reservation(id, userId, seatId, slot, state, null, null, slot + 900);
    }

    @Test
    @SuppressWarnings("unchecked")
    public void insertLockAndOccupiedTest() {
        when(cache.list(eq("campus:reservation:occupied:" + SLOT), eq(Long.class), any(Supplier.class)))
                .thenAnswer(invocation -> ((Supplier<List<Long>>) invocation.getArgument(2)).get());

        Reservation r = reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED);
        dao.insert(r);

        Reservation locked = dao.lock(100L);
        assertNotNull(locked);
        assertEquals(100L, locked.id());
        assertEquals(1L, locked.userId());
        assertEquals(10L, locked.seatId());
        assertEquals(SLOT, locked.slot());
        assertEquals(BookingState.RESERVED, locked.state());
        assertEquals(SLOT + 900, locked.deadline());
        assertNull(dao.lock(999L));

        assertEquals(List.of(10L), dao.occupied(SLOT));
        assertEquals(1, jdbc.queryForObject("select count(*) from claims", Integer.class));
        verify(cache).invalidateAfterCommit("campus:reservation:occupied:" + SLOT);
    }

    @Test
    public void duplicateClaimTest() {
        dao.insert(reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED));

        assertThrows(
                DuplicateKeyException.class,
                () ->
                        dao.insert(
                                reservation(101L, 2L, 10L, SLOT, BookingState.RESERVED)));
    }

    @Test
    public void allocateIdTest() {
        long first = dao.allocateId();
        long second = dao.allocateId();
        assertEquals(first + 1, second);
        assertTrue(first >= 1);
    }

    @Test
    public void updateAndReleaseTest() {
        dao.insert(reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED));
        Reservation cancelled =
                new Reservation(100L, 1L, 10L, SLOT, BookingState.CANCELLED, null, null, SLOT + 900);
        dao.update(cancelled);
        assertEquals(BookingState.CANCELLED, dao.lock(100L).state());

        clearInvocations(cache);
        dao.release(100L, SLOT);
        assertEquals(0, jdbc.queryForObject("select count(*) from claims", Integer.class));
        verify(cache).invalidateAfterCommit("campus:reservation:occupied:" + SLOT);
    }

    @Test
    public void mineAndWindowTest() {
        dao.insert(reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED));
        dao.insert(reservation(101L, 1L, 11L, SLOT + 3600, BookingState.CHECKED_IN));
        dao.insert(reservation(102L, 2L, 12L, SLOT, BookingState.RESERVED));

        PageResult<Booking> first = dao.mine(1L, 1, 1);
        assertEquals(2, first.total());
        assertEquals(1, first.items().size());
        assertEquals(101L, first.items().get(0).id());

        PageResult<Booking> second = dao.mine(1L, 2, 1);
        assertEquals(1, second.items().size());
        assertEquals(100L, second.items().get(0).id());

        List<Booking> window = dao.window(SLOT, SLOT + 3600);
        assertEquals(2, window.size());
        assertTrue(window.stream().anyMatch(b -> b.id() == 100L));
        assertTrue(window.stream().anyMatch(b -> b.id() == 102L));
    }

    @Test
    public void dueTest() {
        Reservation first = reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED);
        Reservation second = reservation(101L, 1L, 11L, SLOT + 3600, BookingState.RESERVED);
        Reservation checkedIn =
                new Reservation(102L, 2L, 12L, SLOT, BookingState.CHECKED_IN, null, null, 100L);
        dao.insert(new Reservation(100L, 1L, 10L, SLOT, BookingState.RESERVED, null, null, 100L));
        dao.insert(new Reservation(101L, 1L, 11L, SLOT + 3600, BookingState.RESERVED, null, null, 500L));
        dao.insert(checkedIn);

        assertEquals(List.of(100L), dao.due(200L));
        assertEquals(List.of(100L, 101L), dao.due(500L));
        assertTrue(dao.due(50L).isEmpty());
    }

    @Test
    public void deliveryTest() {
        DeliveryEvent first =
                new DeliveryEvent("event-1", 1L, "RESERVED", "预约成功 #1", 10L, SLOT);
        DeliveryEvent second =
                new DeliveryEvent("event-2", 2L, "PENALTY", "违约扣分 #2", 11L, SLOT);
        dao.enqueue(first);
        dao.enqueue(second);

        List<DeliveryEvent> pending = dao.pending();
        assertEquals(2, pending.size());
        assertEquals(first, pending.get(0));
        assertEquals(second, pending.get(1));

        dao.delivered("event-1");
        List<DeliveryEvent> remaining = dao.pending();
        assertEquals(1, remaining.size());
        assertEquals(second, remaining.get(0));
    }
}
