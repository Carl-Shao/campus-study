package cn.campus.user.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.Identity;
import cn.campus.core.common.dto.Notice;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.UserName;
import cn.campus.core.util.JwtUtil;
import cn.campus.core.util.RedisUtil;
import cn.campus.user.UserTestApplication;
import cn.campus.user.bo.Account;
import cn.campus.user.dao.AccountDao;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(classes = UserTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class AccountServiceTest {

    @Autowired
    private AccountService service;

    @Autowired
    private AccountDao dao;

    @Autowired
    private JwtUtil jwtUtil;

    @MockBean
    private RedisUtil redisUtil;

    @MockBean
    private NoticeClient noticeClient;

    @Test
    public void registerAndLoginTest() {
        service.register("alice", "Password123", Role.STUDENT);
        Account account = dao.named("alice");
        assertNotNull(account);
        assertEquals(Role.STUDENT, account.role());
        assertEquals(100, account.credit());

        String token = service.login("alice", "Password123");
        Identity identity = jwtUtil.verifyBearer("Bearer " + token);
        assertEquals(account.id(), identity.id());
        assertEquals(Role.STUDENT, identity.role());
    }

    @Test
    public void registerValidationTest() {
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.register("admin", "Password123", Role.STUDENT));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.register("ab", "Password123", Role.STUDENT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.register("bad name", "Password123", Role.STUDENT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.register("alice", "short", Role.STUDENT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.register("alice", "x".repeat(73), Role.STUDENT));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    public void duplicateRegistrationTest() {
        service.register("bob", "Password123", Role.STUDENT);
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.register("bob", "Password123", Role.STUDENT));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    public void loginFailureTest() {
        service.register("carol", "Password123", Role.STUDENT);
        ResponseStatusException ex =
                assertThrows(
                        ResponseStatusException.class,
                        () -> service.login("carol", "WrongPassword"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.login("nobody", "Password123"));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());

        ex = assertThrows(
                ResponseStatusException.class,
                () -> service.login("carol", null));
        assertEquals(HttpStatus.UNAUTHORIZED, ex.getStatusCode());
    }

    @Test
    public void accountAndPageTest() {
        service.register("dave", "Password123", Role.STUDENT);
        Account account = dao.named("dave");

        cn.campus.core.common.dto.Account view = service.account(account.id());
        assertEquals("dave", view.username());
        assertEquals(100, view.credit());

        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> service.account(-1L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());

        PageResult<cn.campus.core.common.dto.Account> page = service.page(1, 2);
        assertTrue(page.total() >= 1);
        assertEquals(2, page.size());
        assertTrue(page.items().size() <= 2);

        List<UserName> names = service.names(List.of(account.id()));
        assertEquals(1, names.size());
        assertEquals("dave", names.get(0).username());
    }

    @Test
    public void penalizeAndCheckInTest() {
        service.register("erin", "Password123", Role.STUDENT);
        Account account = dao.named("erin");

        service.penalize(account.id(), "booking-1-PENALTY", 1L, 100L);
        Account afterPenalty = dao.find(account.id(), false);
        assertEquals(90, afterPenalty.credit());
        assertEquals(1, afterPenalty.consecutiveNoShows());
        assertFalse(afterPenalty.blocked());
        assertEquals(1, dao.events(account.id()).size());

        service.penalize(account.id(), "booking-1-PENALTY", 1L, 100L);
        assertEquals(90, dao.find(account.id(), false).credit());
        assertEquals(1, dao.events(account.id()).size());

        service.checkIn(account.id(), "booking-1-CHECK_IN", 1L, 200L);
        Account afterCheckIn = dao.find(account.id(), false);
        assertEquals(90, afterCheckIn.credit());
        assertEquals(0, afterCheckIn.consecutiveNoShows());
        assertEquals(2, dao.events(account.id()).size());
    }

    @Test
    public void penaltiesEventuallyBlacklistTest() {
        service.register("frank", "Password123", Role.STUDENT);
        Account account = dao.named("frank");

        service.penalize(account.id(), "booking-1-PENALTY", 1L, 100L);
        service.penalize(account.id(), "booking-2-PENALTY", 2L, 200L);
        assertFalse(dao.find(account.id(), false).blocked());

        service.penalize(account.id(), "booking-3-PENALTY", 3L, 300L);
        Account blocked = dao.find(account.id(), false);
        assertEquals(55, blocked.credit());
        assertEquals(3, blocked.consecutiveNoShows());
        assertTrue(blocked.blocked());

        List<Notice> pending = dao.pending();
        assertTrue(
                pending.stream()
                        .anyMatch(n -> n.userId() == account.id() && "BLACKLIST".equals(n.kind())));
    }

    @Test
    public void blockAndUnblockTest() {
        service.register("grace", "Password123", Role.STUDENT);
        Account account = dao.named("grace");

        service.block(account.id(), true);
        assertTrue(dao.find(account.id(), false).blocked());
        long noticeCount = dao.pending().stream().filter(n -> n.userId() == account.id()).count();
        assertEquals(1, noticeCount);

        service.block(account.id(), true);
        noticeCount = dao.pending().stream().filter(n -> n.userId() == account.id()).count();
        assertEquals(1, noticeCount);

        service.block(account.id(), false);
        assertFalse(dao.find(account.id(), false).blocked());
        ResponseStatusException ex =
                assertThrows(ResponseStatusException.class, () -> service.block(-1L, true));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    public void logoutTest() {
        service.register("henry", "Password123", Role.STUDENT);
        String token = service.login("henry", "Password123");
        service.logout("Bearer " + token);
        verify(redisUtil).revoke(anyString(), any(Duration.class));
    }
}
