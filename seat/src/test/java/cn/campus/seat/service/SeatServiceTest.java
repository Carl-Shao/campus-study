package cn.campus.seat.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import cn.campus.core.util.RedisUtil;
import cn.campus.seat.SeatTestApplication;
import cn.campus.seat.dao.SeatDao;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = SeatTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class SeatServiceTest {

    @Autowired
    private SeatService service;

    @Autowired
    private SeatDao dao;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private RedisUtil cache;

    @BeforeEach
    public void setUp() {
        jdbc.update(
                "insert into study_rooms(id,campus,building,floor_name,room,open_time,close_time,enabled)"
                        + " values(1,'主校区','图书馆','1F','101','07:00:00','22:00:00',true)");
        jdbc.update(
                "insert into seats(id,room_id,seat_code,label,line_no,pos_x,pos_y,rotation,has_power,status,status_reason)"
                        + " values(1,1,'LIB-101-01','01',1,1.0,2.0,0.0,true,'FREE',null)");
    }

    @Test
    @SuppressWarnings("unchecked")
    public void listAndGetTest() {
        when(cache.list(eq("campus:seat:catalog"), eq(Seat.class), any(Supplier.class)))
                .thenAnswer(invocation -> ((Supplier<List<Seat>>) invocation.getArgument(2)).get());

        List<Seat> seats = service.list();
        assertEquals(1, seats.size());
        assertEquals(1L, seats.get(0).id());
        assertEquals("LIB-101-01", seats.get(0).seatCode());
        verify(cache).list(eq("campus:seat:catalog"), eq(Seat.class), any(Supplier.class));

        Seat seat = service.get(1L);
        assertEquals(1L, seat.id());
        assertEquals(SeatStatus.FREE, seat.status());
    }

    @Test
    public void getNotFoundTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> service.get(999L));
        assertEquals(Reason.SEAT_NOT_FOUND, ex.reason);
    }

    @Test
    public void maintenanceAndReleaseTest() {
        service.maintenance(1L, true, "座椅损坏");
        assertEquals(SeatStatus.MAINTENANCE, dao.find(1L).status());
        assertEquals("座椅损坏", dao.find(1L).statusReason());
        verify(cache, atLeastOnce()).invalidateAfterCommit("campus:seat:catalog");

        service.maintenance(1L, false, null);
        assertEquals(SeatStatus.FREE, dao.find(1L).status());
        assertNull(dao.find(1L).statusReason());

        clearInvocations(cache);
        service.maintenance(1L, false, null);
        assertEquals(SeatStatus.FREE, dao.find(1L).status());
        verify(cache).invalidateAfterCommit("campus:seat:catalog");
    }

    @Test
    public void maintenanceNotFoundTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> service.maintenance(999L, true, "损坏"));
        assertEquals(Reason.SEAT_NOT_FOUND, ex.reason);
    }
}
