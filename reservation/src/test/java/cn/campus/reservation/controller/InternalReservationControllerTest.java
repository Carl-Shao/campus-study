package cn.campus.reservation.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Booking;
import cn.campus.core.common.dto.BookingState;
import cn.campus.reservation.service.ReservationService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
public class InternalReservationControllerTest {

    @Mock
    private ReservationService service;

    private MockMvc mockMvc;

    @BeforeEach
    public void setUp() {
        mockMvc =
                MockMvcBuilders.standaloneSetup(new InternalReservationController(service)).build();
    }

    @Test
    public void windowTest() throws Exception {
        Booking booking =
                new Booking(1L, 2L, 3L, 3600L, BookingState.RESERVED, null, null, 4000L);
        when(service.window(3600L, 7200L)).thenReturn(List.of(booking));

        mockMvc.perform(get("/internal/bookings").param("from", "3600").param("to", "7200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data[0].id", is(1)))
                .andExpect(jsonPath("$.data[0].userId", is(2)))
                .andExpect(jsonPath("$.data[0].state", is("RESERVED")));
    }
}
