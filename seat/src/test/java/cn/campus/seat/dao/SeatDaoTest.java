package cn.campus.seat.dao;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.util.RedisUtil;
import cn.campus.seat.SeatTestApplication;
import cn.campus.seat.bo.StudySeat;
import java.time.LocalTime;
import java.util.List;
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
public class SeatDaoTest {

    @Autowired
    private SeatDao dao;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private RedisUtil redisUtil;

    @BeforeEach
    public void setUp() {
        jdbc.update(
                "insert into study_rooms(id,campus,building,floor_name,room,open_time,close_time,enabled)"
                        + " values(1,'主校区','图书馆','1F','101','07:00:00','22:00:00',true)");
        jdbc.update(
                "insert into seats(id,room_id,seat_code,label,line_no,pos_x,pos_y,rotation,has_power,status,status_reason)"
                        + " values(1,1,'LIB-101-01','01',1,1.5,2.5,0.0,true,'FREE',null)");
        jdbc.update(
                "insert into seats(id,room_id,seat_code,label,line_no,pos_x,pos_y,rotation,has_power,status,status_reason)"
                        + " values(2,1,'LIB-101-02','02',1,3.5,4.5,3.14,false,'MAINTENANCE','损坏')");
    }

    @Test
    public void listAndFindTest() {
        List<StudySeat> seats = dao.list();
        assertEquals(2, seats.size());
        assertEquals(1L, seats.get(0).id());
        assertEquals("LIB-101-01", seats.get(0).seatCode());
        assertEquals(SeatType.POWER, seats.get(0).type());
        assertEquals(SeatStatus.FREE, seats.get(0).status());
        assertTrue(seats.get(0).roomEnabled());
        assertEquals(LocalTime.of(7, 0), seats.get(0).openTime());
        assertEquals(LocalTime.of(22, 0), seats.get(0).closeTime());

        assertEquals(2L, seats.get(1).id());
        assertEquals(SeatType.STANDARD, seats.get(1).type());
        assertEquals(SeatStatus.MAINTENANCE, seats.get(1).status());
        assertEquals("损坏", seats.get(1).statusReason());

        StudySeat seat = dao.find(1L);
        assertNotNull(seat);
        assertEquals("01", seat.label());
        assertNull(dao.find(999L));

        StudySeat locked = dao.lock(1L);
        assertNotNull(locked);
        assertEquals("LIB-101-01", locked.seatCode());
        assertNull(dao.lock(999L));
    }

    @Test
    public void updateStatusTest() {
        StudySeat seat = dao.find(1L);
        StudySeat next = seat.maintenance(true, "维修中");
        dao.updateStatus(next);

        StudySeat updated = dao.find(1L);
        assertEquals(SeatStatus.MAINTENANCE, updated.status());
        assertEquals("维修中", updated.statusReason());
    }
}
