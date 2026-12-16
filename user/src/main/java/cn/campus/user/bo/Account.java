package cn.campus.user.bo;

import cn.campus.core.common.dto.Notice;
import cn.campus.core.common.dto.Role;
import cn.campus.core.exception.*;

/** 账号领域对象，维护账号信用状态不变量并负责对外视图转换。 */
public record Account(
        long id,
        String username,
        Role role,
        int credit,
        boolean blocked,
        int consecutiveNoShows) {
    public Account {
        if (id <= 0) throw new BusinessException(Reason.INVALID_PARAMETER, "账号无效");
        if (username == null || username.isBlank())
            throw new BusinessException(Reason.INVALID_PARAMETER, "用户名不能为空");
        if (role == null) throw new BusinessException(Reason.INVALID_PARAMETER, "角色不能为空");
        if (credit < 0 || credit > 100)
            throw new BusinessException(Reason.INVALID_PARAMETER, "信用分范围为 0～100");
        if (consecutiveNoShows < 0)
            throw new BusinessException(Reason.INVALID_PARAMETER, "连续违约次数不能为负");
    }

    public Account apply(CreditPolicy policy) {
        return new Account(
                id, username, role, policy.credit(), policy.blocked(), policy.consecutiveNoShows());
    }

    public Account blocked(boolean value) {
        return new Account(id, username, role, credit, value, consecutiveNoShows);
    }

    public Notice blacklistNotice(String eventKey) {
        return new Notice(eventKey, id, "BLACKLIST", "账号已列入黑名单");
    }

    public cn.campus.core.common.dto.Account view() {
        return new cn.campus.core.common.dto.Account(
                id, username, role, credit, blocked, consecutiveNoShows);
    }
}
