package cn.campus.user.dao;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.core.exception.BusinessException;
import cn.campus.core.exception.Reason;
import cn.campus.user.bo.*;
import cn.campus.user.mapper.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@Component
public final class AccountDao {
    private final AccountMapper db;

    public AccountDao(AccountMapper db) {
        this.db = db;
    }

    public Account require(long id, boolean lock) {
        var account = lock ? db.lock(id) : db.get(id);
        if (account == null)
            throw new BusinessException(
                    Reason.USER_NOT_FOUND);
        return account.view();
    }

    public void change(Account old, CreditPolicy next) {
        db.save(old.id(), next.credit(), next.blocked());
        if (!old.blocked() && next.blocked()) {
            db.enqueue(new Notice(UUID.randomUUID().toString(), old.id(), "BLACKLIST", "账号已列入黑名单"));
        }
    }

    public void create(String name, String hash, Role role) {
        db.create(name, hash, role);
    }

    public String hash(String name) {
        return db.hash(name);
    }

    public Account named(String name) {
        var row = db.named(name);
        return row == null ? null : row.view();
    }

    public boolean recordPenaltyOnce(String key, long id) {
        if (db.applied(key) > 0) return false;
        db.mark(key, id);
        return true;
    }

    public List<Notice> pending() {
        return db.pending();
    }

    public void delivered(String key) {
        db.delivered(key);
    }

    public PageResult<Account> page(int page, int size) {
        long offset = PageResult.offset(page, size);
        return new PageResult<>(
                db.count(),
                page,
                size,
                db.page(size, offset).stream().map(cn.campus.user.mapper.po.AccountPo::view).toList());
    }

    public List<UserName> names(List<Long> ids) {
        return ids.isEmpty() ? List.of() : db.names(ids);
    }
}
