package cn.campus.seat.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.seat.SeatTestApplication;
import cn.campus.seat.dao.SeatDao;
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

@SpringBootTest(classes = SeatTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AdminSeatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private SeatDao dao;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private RedisUtil cache;

    private String adminToken;
    private String studentToken;

    @BeforeEach
    public void setUp() {
        jdbc.update(
                "insert into study_rooms(id,campus,building,floor_name,room,open_time,close_time,enabled)"
                        + " values(1,'主校区','图书馆','1F','101','07:00:00','22:00:00',true)");
        jdbc.update(
                "insert into seats(id,room_id,seat_code,label,line_no,pos_x,pos_y,rotation,has_power,status,status_reason)"
                        + " values(1,1,'LIB-101-01','01',1,1.0,2.0,0.0,true,'FREE',null)");
        adminToken = jwtUtil.issue(new Identity(1L, Role.ADMIN));
        studentToken = jwtUtil.issue(new Identity(10L, Role.STUDENT));
    }

    @Test
    public void maintainAndReleaseTest() throws Exception {
        mockMvc.perform(put("/admin/seats/{id}/maintenance", 1L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true,\"reason\":\"座椅损坏\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));
        assertEquals(SeatStatus.MAINTENANCE, dao.find(1L).status());
        assertEquals("座椅损坏", dao.find(1L).statusReason());

        mockMvc.perform(put("/admin/seats/{id}/maintenance", 1L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));
        assertEquals(SeatStatus.FREE, dao.find(1L).status());
        assertNull(dao.find(1L).statusReason());
    }

    @Test
    public void validationTest() throws Exception {
        mockMvc.perform(put("/admin/seats/{id}/maintenance", 1L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));
    }

    @Test
    public void unknownSeatTest() throws Exception {
        mockMvc.perform(put("/admin/seats/{id}/maintenance", 999L)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errno", is(43001)));
    }

    @Test
    public void studentForbiddenTest() throws Exception {
        mockMvc.perform(put("/admin/seats/{id}/maintenance", 1L)
                        .header("Authorization", "Bearer " + studentToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errno", is(40003)));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(put("/admin/seats/{id}/maintenance", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"enabled\":true}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
