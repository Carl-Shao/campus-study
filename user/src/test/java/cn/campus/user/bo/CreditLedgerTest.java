package cn.campus.user.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.common.dto.Role;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import java.util.List;
import org.junit.jupiter.api.Test;

public class CreditLedgerTest {

    private Account account() {
        return new Account(1L, "alice", Role.STUDENT, 100, false, 0);
    }

    @Test
    public void firstNoShowTest() {
        CreditLedger ledger = new CreditLedger(account(), List.of());
        CreditChange change =
                ledger.record(CreditEvent.noShow(1L, "booking-1-PENALTY", 1L, 100L));
        assertEquals(90, change.account().credit());
        assertEquals(1, change.account().consecutiveNoShows());
        assertEquals(10, change.points());
        assertFalse(change.account().blocked());
        assertFalse(change.newlyBlocked());
    }

    @Test
    public void consecutiveNoShowsBlockAccountTest() {
        CreditEvent first = CreditEvent.noShow(1L, "booking-1-PENALTY", 1L, 100L);
        CreditEvent second = CreditEvent.noShow(1L, "booking-2-PENALTY", 2L, 200L);
        CreditEvent third = CreditEvent.noShow(1L, "booking-3-PENALTY", 3L, 300L);
        CreditLedger ledger = new CreditLedger(account(), List.of());

        CreditChange c1 = ledger.record(first);
        assertEquals(10, c1.points());
        CreditChange c2 = new CreditLedger(c1.account(), List.of(first)).record(second);
        assertEquals(15, c2.points());
        assertEquals(75, c2.account().credit());
        CreditChange c3 =
                new CreditLedger(c2.account(), List.of(first, second)).record(third);
        assertEquals(20, c3.points());
        assertEquals(55, c3.account().credit());
        assertTrue(c3.account().blocked());
        assertTrue(c3.newlyBlocked());
    }

    @Test
    public void checkInResetsConsecutiveTest() {
        CreditEvent noShow = CreditEvent.noShow(1L, "booking-1-PENALTY", 1L, 100L);
        Account afterNoShow = new Account(1L, "alice", Role.STUDENT, 90, false, 1);
        CreditChange change =
                new CreditLedger(afterNoShow, List.of(noShow))
                        .record(CreditEvent.checkIn(1L, "booking-2-CHECK_IN", 2L, 200L));
        assertEquals(90, change.account().credit());
        assertEquals(0, change.account().consecutiveNoShows());
        assertEquals(0, change.points());
        assertFalse(change.newlyBlocked());
    }

    @Test
    public void replayOrderUsesSlotTest() {
        CreditEvent laterNoShow =
                CreditEvent.noShow(1L, "booking-2-PENALTY", 2L, 2000L);
        CreditEvent earlierCheckIn =
                CreditEvent.checkIn(1L, "booking-1-CHECK_IN", 1L, 1000L);
        CreditLedger ledger = new CreditLedger(account(), List.of(laterNoShow));
        CreditChange change = ledger.record(earlierCheckIn);
        assertEquals(0, change.points());
        assertEquals(90, change.account().credit());
        assertEquals(1, change.account().consecutiveNoShows());
    }

    @Test
    public void invalidLedgerAndEventTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> new CreditLedger(null, List.of()));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        CreditLedger ledger = new CreditLedger(account(), null);
        assertEquals(List.of(), ledger.events());

        ex = assertThrows(BusinessException.class, () -> ledger.record(null));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);

        ex = assertThrows(
                BusinessException.class,
                () -> ledger.record(
                        CreditEvent.noShow(2L, "booking-1-PENALTY", 1L, 100L)));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }

    @Test
    public void blockedAccountStaysBlockedTest() {
        Account blocked = new Account(1L, "alice", Role.STUDENT, 100, true, 0);
        CreditChange change =
                new CreditLedger(blocked, List.of())
                        .record(CreditEvent.checkIn(1L, "booking-1-CHECK_IN", 1L, 100L));
        assertTrue(change.account().blocked());
        assertFalse(change.newlyBlocked());
    }
}
