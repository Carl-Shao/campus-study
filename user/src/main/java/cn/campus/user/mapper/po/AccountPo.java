package cn.campus.user.mapper.po;

import cn.campus.core.common.dto.Role;
import cn.campus.user.bo.Account;

public record AccountPo(
        long id,
        String username,
        Role role,
        int credit,
        boolean blocked,
        int consecutiveNoShows) {
    public Account domain() {
        return new Account(id, username, role, credit, blocked, consecutiveNoShows);
    }

    public cn.campus.core.common.dto.Account view() {
        return domain().view();
    }
}
