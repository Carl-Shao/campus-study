package cn.campus.user.dao;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.user.bo.*;
import cn.campus.user.bo.Account;
import cn.campus.user.mapper.*;
import cn.campus.user.mapper.po.AccountPo;
import java.util.*;
import org.springframework.stereotype.*;

@Component
public final class AccountDao {
    private final AccountMapper db;

    public AccountDao(AccountMapper db) {
        this.db = db;
    }

    public Account find(long id, boolean lock) {
        var row = lock ? db.lock(id) : db.get(id);
        return row == null ? null : row.domain();
    }

    public void save(Account account) {
        db.save(
                account.id(),
                account.credit(),
                account.blocked(),
                account.consecutiveNoShows());
    }

    public void create(String name, String hash, Role role) {
        db.create(name, hash, role);
    }

    public String hash(String name) {
        return db.hash(name);
    }

    public Account named(String name) {
        var row = db.named(name);
        return row == null ? null : row.domain();
    }

    public boolean applied(String key) {
        return db.applied(key) > 0;
    }

    public void record(CreditEvent event, int points) {
        db.recordEvent(
                event.eventKey(),
                event.userId(),
                event.bookingId(),
                event.slot(),
                event.kind().name(),
                points);
        if (event.kind() == CreditEvent.Kind.NO_SHOW)
            db.recordPenalty(event.eventKey(), event.userId(), points, "超时未签到");
    }

    public List<CreditEvent> events(long id) {
        return db.events(id);
    }

    public void enqueue(Notice notice) {
        db.enqueue(notice);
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
                db.page(size, offset).stream().map(AccountPo::domain).toList());
    }

    public List<UserName> names(List<Long> ids) {
        return ids.isEmpty() ? List.of() : db.names(ids);
    }
}
