package cn.campus.user.mapper.po;

import cn.campus.core.common.dto.Account;

public record AccountPo(long id, String username, String role, int credit, boolean blocked) {
  public Account view() {
    return new Account(id, username, role, credit, blocked);
  }
}
