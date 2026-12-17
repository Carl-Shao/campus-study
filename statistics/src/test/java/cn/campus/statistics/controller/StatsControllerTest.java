package cn.campus.statistics.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.client.BookingClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.Result;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.statistics.StatisticsTestApplication;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = StatisticsTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class StatsControllerTest {

    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private SeatClient seats;

    @MockBean
    private BookingClient bookings;

    @MockBean
    private UserClient users;

    @MockBean
    private RedisUtil redisUtil;

    private long from;
    private long to;
    private String adminToken;
    private String studentToken;

    @BeforeEach
    public void setUp() {
        from = ZonedDateTime.of(2020, 1, 1, 8, 0, 0, 0, ZONE).toEpochSecond();
        to = from + 7200;
        adminToken = jwtUtil.issue(new Identity(1L, Role.ADMIN));
        studentToken = jwtUtil.issue(new Identity(10L, Role.STUDENT));

        Seat seat =
                new Seat(
                        1L,
                        "主校区",
                        "图书馆",
                        "1F",
                        "101",
                        "01",
                        1L,
                        SeatType.STANDARD,
                        SeatStatus.FREE,
                        "LIB-101-01",
                        1,
                        1.0,
                        2.0,
                        0.0,
                        null,
                        true,
                        LocalTime.of(7, 0),
                        LocalTime.of(22, 0));
        when(seats.list()).thenReturn(Result.ok(List.of(seat)));
        when(bookings.window(from, to)).thenReturn(Result.ok(List.of()));
    }

    @Test
    public void reportTest() throws Exception {
        mockMvc.perform(get("/admin/statistics")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", Long.toString(from))
                        .param("to", Long.toString(to)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.heatmap.length()", is(2)))
                .andExpect(jsonPath("$.data.rooms.length()", is(2)))
                .andExpect(jsonPath("$.data.violations.length()", is(0)));
    }

    @Test
    public void heatmapPaginationTest() throws Exception {
        mockMvc.perform(get("/admin/statistics/heatmap")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", Long.toString(from))
                        .param("to", Long.toString(to))
                        .param("page", "1")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.total", is(2)))
                .andExpect(jsonPath("$.data.page", is(1)))
                .andExpect(jsonPath("$.data.size", is(1)))
                .andExpect(jsonPath("$.data.items.length()", is(1)))
                .andExpect(jsonPath("$.data.items[0].slot", is((int) from)));

        mockMvc.perform(get("/admin/statistics/heatmap")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", Long.toString(from))
                        .param("to", Long.toString(to))
                        .param("page", "2")
                        .param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()", is(1)))
                .andExpect(jsonPath("$.data.items[0].slot", is((int) (from + 3600))));
    }

    @Test
    public void invalidRangeTest() throws Exception {
        mockMvc.perform(get("/admin/statistics")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("from", Long.toString(from + 1))
                        .param("to", Long.toString(to)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));
    }

    @Test
    public void studentForbiddenTest() throws Exception {
        mockMvc.perform(get("/admin/statistics")
                        .header("Authorization", "Bearer " + studentToken)
                        .param("from", Long.toString(from))
                        .param("to", Long.toString(to)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errno", is(40003)));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(
                        get("/admin/statistics")
                                .param("from", Long.toString(from))
                                .param("to", Long.toString(to)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
