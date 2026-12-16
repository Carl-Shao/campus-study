package cn.campus.user.bo;

import cn.campus.core.exception.*;

/** 一次信用事件处理后的账号状态与本次扣分。 */
public record CreditChange(
        Account account, CreditEvent event, int points, boolean newlyBlocked) {
    public CreditChange {
        if (account == null || event == null)
            throw new BusinessException(Reason.INVALID_PARAMETER, "账号变化不能为空");
        if (points < 0) throw new BusinessException(Reason.INVALID_PARAMETER, "扣分不能为负");
    }
}
