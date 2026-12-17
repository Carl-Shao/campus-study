package cn.campus.user.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.user.UserTestApplication;
import cn.campus.user.bo.Account;
import cn.campus.user.dao.AccountDao;
import cn.campus.user.service.AccountService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = UserTestApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
public class AdminAccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AccountService service;

    @Autowired
    private AccountDao dao;

    @MockBean
    private RedisUtil redisUtil;

    @MockBean
    private NoticeClient noticeClient;

    private String adminToken;
    private String studentToken;
    private Account target;

    @BeforeEach
    public void setUp() {
        adminToken = jwtUtil.issue(new Identity(1L, Role.ADMIN));
        service.register("target", "Password123", Role.STUDENT);
        target = dao.named("target");
        studentToken = jwtUtil.issue(new Identity(target.id(), Role.STUDENT));
    }

    @Test
    public void listUsersTest() throws Exception {
        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.page", is(1)))
                .andExpect(jsonPath("$.data.size", is(2)))
                .andExpect(jsonPath("$.data.items").isArray());
    }

    @Test
    public void listUsersInvalidPageTest() throws Exception {
        mockMvc.perform(get("/admin/users")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("page", "1")
                        .param("size", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errno", is(40000)));
    }

    @Test
    public void blacklistAndUnblockTest() throws Exception {
        mockMvc.perform(put("/admin/users/{id}/blacklist", target.id())
                        .header("Authorization", "Bearer " + adminToken)
                        .param("blocked", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)));
        assertTrue(dao.find(target.id(), false).blocked());

        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.blocked", is(true)));

        mockMvc.perform(put("/admin/users/{id}/blacklist", target.id())
                        .header("Authorization", "Bearer " + adminToken)
                        .param("blocked", "false"))
                .andExpect(status().isOk());
        assertFalse(dao.find(target.id(), false).blocked());
    }

    @Test
    public void blacklistUnknownUserTest() throws Exception {
        mockMvc.perform(put("/admin/users/{id}/blacklist", 999999L)
                        .header("Authorization", "Bearer " + adminToken)
                        .param("blocked", "true"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errno", is(40004)));
    }

    @Test
    public void studentForbiddenTest() throws Exception {
        mockMvc.perform(get("/admin/users").header("Authorization", "Bearer " + studentToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errno", is(40003)));
    }

    @Test
    public void unauthenticatedTest() throws Exception {
        mockMvc.perform(get("/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
