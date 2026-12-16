package cn.campus.user.bo;

import cn.campus.core.exception.*;

/** 信用分策略：根据当前信用分和连续违约次数计算新状态。 */
public record CreditPolicy(int credit, int consecutiveNoShows, boolean blocked) {
    public static final int INITIAL_CREDIT = 100;
    public static final int BLACKLIST_BELOW = 60;

    public CreditPolicy {
        if (credit < 0 || credit > 100)
            throw new BusinessException(Reason.INVALID_PARAMETER, "信用分范围为 0～100");
        if (consecutiveNoShows < 0)
            throw new BusinessException(Reason.INVALID_PARAMETER, "连续违约次数不能为负");
    }

    public CreditPolicy(int credit, boolean blocked) {
        this(credit, 0, blocked);
    }

    public static CreditPolicy initial() {
        return new CreditPolicy(INITIAL_CREDIT, 0, false);
    }

    public CreditPolicy recordNoShow() {
        int nextCount = consecutiveNoShows + 1;
        int deduction = nextCount == 1 ? 10 : nextCount == 2 ? 15 : 20;
        int nextCredit = Math.max(0, credit - deduction);
        return new CreditPolicy(nextCredit, nextCount, blocked || nextCredit < BLACKLIST_BELOW);
    }

    public CreditPolicy recordCheckIn() {
        return new CreditPolicy(credit, 0, blocked);
    }
}
