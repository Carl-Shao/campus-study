package cn.campus.user.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Notice;
import cn.campus.core.common.dto.Role;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import org.junit.jupiter.api.Test;

public class AccountTest {

    @Test
    public void validAccountTest() {
        Account account = new Account(1L, "alice", Role.STUDENT, 100, false, 0);
        assertEquals(1L, account.id());
        assertEquals("alice", account.username());
        assertEquals(Role.STUDENT, account.role());
        assertEquals(100, account.credit());
        assertFalse(account.blocked());
        assertEquals(0, account.consecutiveNoShows());
    }

    @Test
    public void invalidAccountTest() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> new Account(0L, "alice", Role.STUDENT, 100, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, " ", Role.STUDENT, 100, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, null, Role.STUDENT, 100, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, "alice", null, 100, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, "alice", Role.STUDENT, 101, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, "alice", Role.STUDENT, -1, false, 0));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> new Account(1L, "alice", Role.STUDENT, 100, false, -1));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void applyAndBlockedTest() {
        Account account = new Account(1L, "alice", Role.STUDENT, 100, false, 0);
        Account applied = account.apply(new CreditPolicy(80, 2, true));
        assertEquals(80, applied.credit());
        assertTrue(applied.blocked());
        assertEquals(2, applied.consecutiveNoShows());
        assertEquals("alice", applied.username());

        Account blocked = account.blocked(true);
        assertTrue(blocked.blocked());
        assertEquals(100, blocked.credit());
        assertFalse(account.blocked());
    }

    @Test
    public void noticeAndViewTest() {
        Account account = new Account(7L, "alice", Role.STUDENT, 55, true, 3);
        Notice notice = account.blacklistNotice("evt-1");
        assertEquals("evt-1", notice.eventKey());
        assertEquals(7L, notice.userId());
        assertEquals("BLACKLIST", notice.kind());
        assertEquals("账号已列入黑名单", notice.message());

        cn.campus.core.common.dto.Account view = account.view();
        assertEquals(7L, view.id());
        assertEquals("alice", view.username());
        assertEquals(Role.STUDENT, view.role());
        assertEquals(55, view.credit());
        assertTrue(view.blocked());
        assertEquals(3, view.consecutiveNoShows());
    }
}
