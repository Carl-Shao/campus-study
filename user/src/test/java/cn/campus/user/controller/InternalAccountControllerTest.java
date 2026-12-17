package cn.campus.user.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.UserName;
import cn.campus.user.service.AccountService;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
public class InternalAccountControllerTest {

    @Mock
    private AccountService service;

    private MockMvc mockMvc;

    @BeforeEach
    public void setUp() {
        mockMvc =
                MockMvcBuilders.standaloneSetup(new InternalAccountController(service)).build();
    }

    @Test
    public void accountTest() throws Exception {
        cn.campus.core.common.dto.Account account =
                new cn.campus.core.common.dto.Account(1L, "internal_user", Role.STUDENT, 100, false, 0);
        when(service.account(1L)).thenReturn(account);

        mockMvc.perform(get("/internal/users/{id}", 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.username", is("internal_user")));
    }

    @Test
    public void penaltyAndCheckInTest() throws Exception {
        mockMvc.perform(post("/internal/users/{id}/penalties/{key}", 1L, "booking-1-PENALTY")
                        .param("bookingId", "1")
                        .param("slot", "3600"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));
        verify(service).penalize(1L, "booking-1-PENALTY", 1L, 3600L);

        mockMvc.perform(post("/internal/users/{id}/check-ins/{key}", 1L, "booking-1-CHECK_IN")
                        .param("bookingId", "1")
                        .param("slot", "3600"))
                .andExpect(status().isOk());
        verify(service).checkIn(1L, "booking-1-CHECK_IN", 1L, 3600L);
    }

    @Test
    public void namesTest() throws Exception {
        when(service.names(List.of(1L))).thenReturn(List.of(new UserName(1L, "internal_user")));

        mockMvc.perform(post("/internal/users/names")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[1]"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data[0].id", is(1)))
                .andExpect(jsonPath("$.data[0].username", is("internal_user")));
    }
}
