package cn.campus.user.controller;

import static org.hamcrest.CoreMatchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Role;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.user.UserTestApplication;
import cn.campus.user.bo.Account;
import cn.campus.user.dao.AccountDao;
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
public class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AccountDao dao;

    @MockBean
    private RedisUtil redisUtil;

    @MockBean
    private NoticeClient noticeClient;

    private Account account;
    private String token;

    @BeforeEach
    public void setUp() {
        dao.create("me_user", "hash", Role.STUDENT);
        account = dao.named("me_user");
        token = jwtUtil.issue(new Identity(account.id(), Role.STUDENT));
    }

    @Test
    public void meTest() throws Exception {
        mockMvc.perform(get("/users/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.errno", is(0)))
                .andExpect(jsonPath("$.data.id", is((int) account.id())))
                .andExpect(jsonPath("$.data.username", is("me_user")))
                .andExpect(jsonPath("$.data.role", is("STUDENT")))
                .andExpect(jsonPath("$.data.credit", is(100)))
                .andExpect(jsonPath("$.data.blocked", is(false)))
                .andExpect(jsonPath("$.data.consecutiveNoShows", is(0)));
    }

    @Test
    public void meWithoutTokenTest() throws Exception {
        mockMvc.perform(get("/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }

    @Test
    public void meWithInvalidTokenTest() throws Exception {
        mockMvc.perform(get("/users/me").header("Authorization", "Bearer invalid"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errno", is(40001)));
    }
}
