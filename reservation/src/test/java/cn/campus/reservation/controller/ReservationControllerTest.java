package cn.campus.reservation.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.Result;
import cn.campus.core.common.dto.Account;
import cn.campus.core.common.dto.BookingState;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.reservation.ReservationTestApplication;
import cn.campus.reservation.bo.Reservation;
import cn.campus.reservation.dao.ReservationDao;
import com.jayway.jsonpath.JsonPath;
import feign.FeignException;
import feign.Request;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = ReservationTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class ReservationControllerTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private ReservationDao dao;

    @MockBean
    private UserClient users;

    @MockBean
    private SeatClient seats;

    @MockBean
    private NoticeClient noticeClient;

    @MockBean
    private RedisUtil cache;

    private long now;
    private long slot;
    private String studentToken;
    private String otherToken;

    @BeforeEach
    public void setUp() {
        now = Instant.now().getEpochSecond();
        slot = (now / 3600) * 3600;
        studentToken = jwtUtil.issue(new Identity(1L, Role.STUDENT));
        otherToken = jwtUtil.issue(new Identity(2L, Role.STUDENT));
        when(users.account(anyLong()))
                .thenReturn(
                        Result.ok(new Account(1L, "alice", Role.STUDENT, 100, false, 0)));
    }

    private Seat seat(long id, SeatStatus status, boolean enabled) {
        int hour = Instant.ofEpochSecond(slot).atZone(ZONE).getHour();
        LocalTime open = LocalTime.of(hour, 0);
        LocalTime close = hour == 23 ? LocalTime.MIDNIGHT : LocalTime.of(hour + 1, 0);
        return new Seat(
                id,
                "主校区",
                "图书馆",
                "1F",
                "101",
                "01",
                1L,
                SeatType.STANDARD,
                status,
                "LIB-101-" + id,
                1,
                1.0,
                2.0,
                0.0,
                null,
                enabled,
                open,
                close);
    }

    private void insertReservation(long id, long userId, BookingState state) {
        dao.insert(
                new Reservation(
                        id, userId, 10L, slot, state, null, null, now + 3000));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void createAndQueryTest() throws Exception {
        when(seats.seat(10L)).thenReturn(Result.ok(seat(10L, SeatStatus.FREE, true)));
        when(cache.list(eq("campus:reservation:occupied:" + slot), eq(Long.class), any(Supplier.class)))
                .thenAnswer(invocation -> ((Supplier<List<Long>>) invocation.getArgument(2)).get());

        String body =
                mockMvc.perform(post("/reservations")
                                .header("Authorization", "Bearer " + studentToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"seatId\":10,\"slot\":" + slot + "}"))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.errno", is(0)))
                        .andExpect(jsonPath("$.data.userId", is(1)))
                        .andExpect(jsonPath("$.data.seatId", is(10)))
                        .andExpect(jsonPath("$.data.slot", is((int) slot)))
                        .andExpect(jsonPath("$.data.state", is("RESERVED")))
                        .andReturn()
                        .getResponse()
                        .getContentAsString();
        int id = JsonPath.read(body, "$.data.id");

        mockMvc.perform(get("/reservations")
                        .header("Authorization", "Bearer " + studentToken)
                        .param("page", "1")
                        .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.total", is(1)))
                .andExpect(jsonPath("$.data.items[0].id", is(id)));

        mockMvc.perform(get("/reservations/occupancy")
                        .header("Authorization", "Bearer " + studentToken)
                        .param("slot", Long.toString(slot)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data[0]", is(10)));
    }

    @Test
    public void invalidSlotTest() throws Exception {
        when(seats.seat(10L)).thenReturn(Result.ok(seat(10L, SeatStatus.FREE, true)));

        mockMvc.perform(post("/reservations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatId\":10,\"slot\":" + (slot + 1) + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(41001)));

        mockMvc.perform(get("/reservations/occupancy")
                        .header("Authorization", "Bearer " + studentToken)
                        .param("slot", Long.toString(slot + 1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(41001)));
    }

    @Test
    public void seatNotFoundTest() throws Exception {
        Request request =
                Request.create(
                        Request.HttpMethod.GET,
                        "http://localhost/internal/seats/999",
                        Map.of(),
                        null,
                        java.nio.charset.StandardCharsets.UTF_8);
        when(seats.seat(999L))
                .thenThrow(new FeignException.NotFound("not found", request, null, Map.of()));

        mockMvc.perform(post("/reservations")
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatId\":999,\"slot\":" + slot + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errno", is(43001)));
    }

    @Test
    public void checkInAndLeaveTest() throws Exception {
        insertReservation(100L, 1L, BookingState.RESERVED);

        mockMvc.perform(post("/reservations/{id}/check-in", 100L)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.state", is("CHECKED_IN")))
                .andExpect(jsonPath("$.data.checkedAt").isNumber());

        mockMvc.perform(post("/reservations/{id}/leave", 100L)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state", is("COMPLETED")))
                .andExpect(jsonPath("$.data.leftAt").isNumber());
    }

    @Test
    public void checkOutAliasTest() throws Exception {
        insertReservation(100L, 1L, BookingState.CHECKED_IN);

        mockMvc.perform(post("/reservations/{id}/check-out", 100L)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state", is("COMPLETED")));
    }

    @Test
    public void cancelTest() throws Exception {
        insertReservation(100L, 1L, BookingState.RESERVED);

        mockMvc.perform(post("/reservations/{id}/cancel", 100L)
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errno", is(40004)));

        mockMvc.perform(post("/reservations/{id}/cancel", 100L)
                        .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.state", is("CANCELLED")));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(get("/reservations"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));

        mockMvc.perform(post("/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"seatId\":10,\"slot\":" + slot + "}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
