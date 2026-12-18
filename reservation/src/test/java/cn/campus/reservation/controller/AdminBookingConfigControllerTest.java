package cn.campus.reservation.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.reservation.ReservationTestApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = ReservationTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AdminBookingConfigControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private UserClient users;

    @MockBean
    private SeatClient seats;

    @MockBean
    private NoticeClient notices;

    @MockBean
    private RedisUtil cache;

    private String adminToken;
    private String studentToken;

    @BeforeEach
    public void setUp() {
        adminToken = jwtUtil.issue(new Identity(1L, Role.ADMIN));
        studentToken = jwtUtil.issue(new Identity(2L, Role.STUDENT));
    }

    @Test
    public void getDefaultTest() throws Exception {
        mockMvc.perform(
                        get("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.graceSeconds", is(900)));
    }

    @Test
    public void updateAndReadTest() throws Exception {
        mockMvc.perform(
                        put("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"graceSeconds\":600}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));

        assertEquals(
                600,
                jdbc.queryForObject(
                        "select grace_seconds from booking_config where id=1", Integer.class));

        mockMvc.perform(
                        get("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.graceSeconds", is(600)));
    }

    @Test
    public void invalidValueTest() throws Exception {
        mockMvc.perform(
                        put("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"graceSeconds\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));

        mockMvc.perform(
                        put("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"graceSeconds\":3601}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));

        mockMvc.perform(
                        put("/admin/booking-config")
                                .header("Authorization", "Bearer " + adminToken)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));
    }

    @Test
    public void studentForbiddenTest() throws Exception {
        mockMvc.perform(
                        get("/admin/booking-config")
                                .header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errno", is(40003)));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(get("/admin/booking-config"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
