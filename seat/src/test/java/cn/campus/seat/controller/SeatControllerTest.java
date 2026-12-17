package cn.campus.seat.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.Seat;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.seat.SeatTestApplication;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = SeatTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class SeatControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private RedisUtil cache;

    private String token;

    @BeforeEach
    public void setUp() {
        jdbc.update(
                "insert into study_rooms(id,campus,building,floor_name,room,open_time,close_time,enabled)"
                        + " values(1,'主校区','图书馆','1F','101','07:00:00','22:00:00',true)");
        jdbc.update(
                "insert into seats(id,room_id,seat_code,label,line_no,pos_x,pos_y,rotation,has_power,status,status_reason)"
                        + " values(1,1,'LIB-101-01','01',1,1.0,2.0,0.0,true,'FREE',null)");
        token = jwtUtil.issue(new Identity(10L, Role.STUDENT));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void listSeatsTest() throws Exception {
        when(cache.list(eq("campus:seat:catalog"), eq(Seat.class), any(Supplier.class)))
                .thenAnswer(invocation -> ((Supplier<List<Seat>>) invocation.getArgument(2)).get());

        mockMvc.perform(get("/seats").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.length()", is(1)))
                .andExpect(jsonPath("$.data[0].id", is(1)))
                .andExpect(jsonPath("$.data[0].seatCode", is("LIB-101-01")))
                .andExpect(jsonPath("$.data[0].campus", is("主校区")))
                .andExpect(jsonPath("$.data[0].type", is("POWER")))
                .andExpect(jsonPath("$.data[0].status", is("FREE")));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(get("/seats"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }

    @Test
    public void invalidTokenTest() throws Exception {
        mockMvc.perform(get("/seats").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
