package cn.campus.user.bo;

import cn.campus.core.exception.*;
import java.util.*;

/** 信用账本领域对象：按预约时段重放事件，计算账号信用状态变化。 */
public record CreditLedger(Account account, List<CreditEvent> events) {
    public CreditLedger {
        if (account == null)
            throw new BusinessException(Reason.INVALID_PARAMETER, "账号不能为空");
        events = events == null ? List.of() : List.copyOf(events);
    }

    public CreditChange record(CreditEvent event) {
        if (event == null)
            throw new BusinessException(Reason.INVALID_PARAMETER, "信用事件不能为空");
        if (event.userId() != account.id())
            throw new BusinessException(Reason.INVALID_PARAMETER, "信用事件与账号不匹配");

        List<CreditEvent> all = new ArrayList<>(events);
        all.add(event);
        all.sort(CreditEvent.ORDER);

        CreditPolicy policy = CreditPolicy.initial();
        int points = 0;
        for (CreditEvent item : all) {
            int before = policy.credit();
            policy =
                    item.kind() == CreditEvent.Kind.CHECK_IN
                            ? policy.recordCheckIn()
                            : policy.recordNoShow();
            if (item.eventKey().equals(event.eventKey()))
                points = Math.max(0, before - policy.credit());
        }

        boolean blocked =
                account.blocked()
                        || (event.kind() == CreditEvent.Kind.NO_SHOW
                                && policy.credit() < CreditPolicy.BLACKLIST_BELOW);
        Account next =
                account.apply(
                        new CreditPolicy(
                                policy.credit(), policy.consecutiveNoShows(), blocked));
        return new CreditChange(next, event, points, !account.blocked() && next.blocked());
    }
}
