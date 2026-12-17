package cn.campus.user.bo;

import static org.junit.jupiter.api.Assertions.*;

import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import org.junit.jupiter.api.Test;

public class CreditPolicyTest {

    @Test
    public void initialTest() {
        CreditPolicy policy = CreditPolicy.initial();
        assertEquals(100, policy.credit());
        assertEquals(0, policy.consecutiveNoShows());
        assertFalse(policy.blocked());
    }

    @Test
    public void recordNoShowTest() {
        CreditPolicy first = CreditPolicy.initial().recordNoShow();
        assertEquals(90, first.credit());
        assertEquals(1, first.consecutiveNoShows());
        assertFalse(first.blocked());

        CreditPolicy second = first.recordNoShow();
        assertEquals(75, second.credit());
        assertEquals(2, second.consecutiveNoShows());
        assertFalse(second.blocked());

        CreditPolicy third = second.recordNoShow();
        assertEquals(55, third.credit());
        assertEquals(3, third.consecutiveNoShows());
        assertTrue(third.blocked());

        CreditPolicy fourth = third.recordNoShow();
        assertEquals(35, fourth.credit());
        assertEquals(4, fourth.consecutiveNoShows());
        assertTrue(fourth.blocked());
    }

    @Test
    public void creditNeverNegativeTest() {
        CreditPolicy policy = new CreditPolicy(5, 3, false).recordNoShow();
        assertEquals(0, policy.credit());
        assertTrue(policy.blocked());
    }

    @Test
    public void recordCheckInTest() {
        CreditPolicy policy = new CreditPolicy(55, 3, true);
        CreditPolicy after = policy.recordCheckIn();
        assertEquals(55, after.credit());
        assertEquals(0, after.consecutiveNoShows());
        assertTrue(after.blocked());

        CreditPolicy normal = CreditPolicy.initial().recordNoShow().recordCheckIn();
        assertEquals(90, normal.credit());
        assertEquals(0, normal.consecutiveNoShows());
        assertFalse(normal.blocked());
    }

    @Test
    public void invalidPolicyTest() {
        BusinessException ex =
                assertThrows(BusinessException.class, () -> new CreditPolicy(-1, 0, false));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
        ex = assertThrows(BusinessException.class, () -> new CreditPolicy(101, 0, false));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
        ex = assertThrows(BusinessException.class, () -> new CreditPolicy(100, -1, false));
        assertEquals(Reason.INVALID_PARAMETER, ex.reason);
    }
}
