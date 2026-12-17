package cn.campus.notification.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Notice;
import cn.campus.core.common.dto.Role;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.notification.NotificationTestApplication;
import cn.campus.notification.service.NoticeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = NotificationTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class NoticeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private NoticeService service;

    @MockBean
    private RedisUtil redisUtil;

    private String token;

    @BeforeEach
    public void setUp() {
        token = jwtUtil.issue(new Identity(1L, Role.STUDENT));
        service.deliver(new Notice("event-1", 1L, "RESERVED", "预约成功 #1"));
        service.deliver(new Notice("event-2", 1L, "CHECK_IN", "签到成功 #2"));
        service.deliver(new Notice("event-3", 2L, "RESERVED", "预约成功 #3"));
    }

    @Test
    public void mineTest() throws Exception {
        mockMvc.perform(get("/notifications").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.length()", is(2)))
                .andExpect(jsonPath("$.data[*].userId", org.hamcrest.Matchers.everyItem(is(1))));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(get("/notifications"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }

    @Test
    public void invalidTokenTest() throws Exception {
        mockMvc.perform(get("/notifications").header("Authorization", "Bearer expired"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
