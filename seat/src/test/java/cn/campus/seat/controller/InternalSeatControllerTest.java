package cn.campus.seat.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Seat;
import cn.campus.core.common.dto.SeatStatus;
import cn.campus.core.common.dto.SeatType;
import cn.campus.seat.service.SeatService;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
public class InternalSeatControllerTest {

    @Mock
    private SeatService service;

    private MockMvc mockMvc;

    private Seat seat;

    @BeforeEach
    public void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new InternalSeatController(service)).build();
        seat =
                new Seat(
                        1L,
                        "主校区",
                        "图书馆",
                        "1F",
                        "101",
                        "01",
                        1L,
                        SeatType.POWER,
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
    }

    @Test
    public void listTest() throws Exception {
        when(service.list()).thenReturn(List.of(seat));

        mockMvc.perform(get("/internal/seats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data[0].id", is(1)))
                .andExpect(jsonPath("$.data[0].seatCode", is("LIB-101-01")));
    }

    @Test
    public void getTest() throws Exception {
        when(service.get(1L)).thenReturn(seat);

        mockMvc.perform(get("/internal/seats/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.id", is(1)))
                .andExpect(jsonPath("$.data.status", is("FREE")));
    }
}
