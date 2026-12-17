package cn.campus.notification.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Notice;
import cn.campus.notification.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
public class InternalNoticeControllerTest {

    @Mock
    private NoticeService service;

    private MockMvc mockMvc;

    @BeforeEach
    public void setUp() {
        mockMvc =
                MockMvcBuilders.standaloneSetup(new InternalNoticeController(service)).build();
    }

    @Test
    public void deliverTest() throws Exception {
        mockMvc.perform(post("/internal/notices")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(
                                "{\"eventKey\":\"event-1\",\"userId\":1,\"kind\":\"RESERVED\","
                                        + "\"message\":\"预约成功\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));

        verify(service).deliver(new Notice("event-1", 1L, "RESERVED", "预约成功"));
    }
}
