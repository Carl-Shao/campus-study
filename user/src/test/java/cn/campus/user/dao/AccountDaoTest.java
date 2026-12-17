package cn.campus.user.dao;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.Notice;
import cn.campus.core.common.dto.Role;
import cn.campus.core.common.dto.UserName;
import cn.campus.core.util.RedisUtil;
import cn.campus.user.UserTestApplication;
import cn.campus.user.bo.Account;
import cn.campus.user.bo.CreditEvent;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(classes = UserTestApplication.class)
@ActiveProfiles("test")
@Transactional
public class AccountDaoTest {

    @Autowired
    private AccountDao dao;

    @MockBean
    private RedisUtil redisUtil;

    @Test
    public void createAndFindTest() {
        dao.create("alice", "hash-alice", Role.STUDENT);
        Account account = dao.named("alice");
        assertNotNull(account);
        assertTrue(account.id() > 0);
        assertEquals("alice", account.username());
        assertEquals(Role.STUDENT, account.role());
        assertEquals(100, account.credit());
        assertFalse(account.blocked());
        assertEquals("hash-alice", dao.hash("alice"));

        Account byId = dao.find(account.id(), false);
        assertNotNull(byId);
        assertEquals("alice", byId.username());
        assertNotNull(dao.find(account.id(), true));
        assertNull(dao.find(-1L, false));
        assertNull(dao.named("nobody"));
        assertNull(dao.hash("nobody"));
    }

    @Test
    public void duplicateUsernameTest() {
        dao.create("bob", "hash-bob", Role.STUDENT);
        assertThrows(
                DuplicateKeyException.class,
                () -> dao.create("bob", "other-hash", Role.STUDENT));
    }

    @Test
    public void saveTest() {
        dao.create("carol", "hash-carol", Role.STUDENT);
        Account account = dao.named("carol");
        Account changed = new Account(account.id(), "carol", Role.STUDENT, 80, true, 2);
        dao.save(changed);

        Account saved = dao.find(account.id(), false);
        assertEquals(80, saved.credit());
        assertTrue(saved.blocked());
        assertEquals(2, saved.consecutiveNoShows());
    }

    @Test
    public void eventsAndPenaltiesTest() {
        dao.create("dave", "hash-dave", Role.STUDENT);
        Account account = dao.named("dave");
        CreditEvent event =
                CreditEvent.noShow(account.id(), "booking-9-PENALTY", null, 3600L);

        assertFalse(dao.applied(event.eventKey()));
        dao.record(event, 10);
        assertTrue(dao.applied(event.eventKey()));

        List<CreditEvent> events = dao.events(account.id());
        assertEquals(1, events.size());
        assertEquals(event.eventKey(), events.get(0).eventKey());
        assertEquals(9L, events.get(0).bookingId());
        assertEquals(CreditEvent.Kind.NO_SHOW, events.get(0).kind());
    }

    @Test
    public void noticeOutboxTest() {
        Notice notice = new Notice("notice-1", 1L, "BLACKLIST", "账号已列入黑名单");
        dao.enqueue(notice);

        List<Notice> pending = dao.pending();
        assertTrue(pending.stream().anyMatch(n -> "notice-1".equals(n.eventKey())));
        dao.delivered("notice-1");
        assertFalse(dao.pending().stream().anyMatch(n -> "notice-1".equals(n.eventKey())));
    }

    @Test
    public void pageAndNamesTest() {
        dao.create("page1", "hash", Role.STUDENT);
        dao.create("page2", "hash", Role.STUDENT);
        dao.create("page3", "hash", Role.STUDENT);

        PageResult<Account> firstPage = dao.page(1, 2);
        assertTrue(firstPage.total() >= 3);
        assertEquals(1, firstPage.page());
        assertEquals(2, firstPage.size());
        assertEquals(2, firstPage.items().size());

        PageResult<Account> secondPage = dao.page(2, 2);
        assertEquals(2, secondPage.items().size());

        Account page1 = dao.named("page1");
        Account page2 = dao.named("page2");
        List<UserName> names = dao.names(List.of(page1.id(), page2.id()));
        assertEquals(2, names.size());
        assertTrue(names.stream().anyMatch(n -> "page1".equals(n.username())));
        assertTrue(names.stream().anyMatch(n -> "page2".equals(n.username())));
        assertTrue(dao.names(List.of()).isEmpty());
    }
}
