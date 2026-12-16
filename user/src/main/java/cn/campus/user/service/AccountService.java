package cn.campus.user.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.core.util.JwtUtil;
import cn.campus.user.bo.Account;
import cn.campus.user.bo.CreditChange;
import cn.campus.user.bo.CreditEvent;
import cn.campus.user.bo.CreditLedger;
import cn.campus.user.dao.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {
    private final AccountDao dao;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    private final JwtUtil jwt;

    public AccountService(AccountDao dao, JwtUtil jwt) {
        this.dao = dao;
        this.jwt = jwt;
    }

    public void register(String name, String password, Role role) {
        if ("admin".equals(name) && role != Role.ADMIN)
            throw new ResponseStatusException(CONFLICT, "用户名已保留");
        if (name == null
                || !name.matches("[A-Za-z0-9_]{3,32}")
                || password == null
                || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72)
            throw new ResponseStatusException(BAD_REQUEST, "检查用户名和密码长度");
        try {
            dao.create(name, encoder.encode(password), role);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(CONFLICT, "用户名已存在");
        }
    }

    public String login(String name, String password) {
        String hash = dao.hash(name);
        if (hash == null || password == null || !encoder.matches(password, hash))
            throw new ResponseStatusException(UNAUTHORIZED);
        Account account = dao.named(name);
        return jwt.issue(new Identity(account.id(), account.role()));
    }

    public cn.campus.core.common.dto.Account account(long id) {
        return required(dao.find(id, false)).view();
    }

    @Transactional
    public void penalize(long id, String key) {
        penalize(id, key, null, null);
    }

    @Transactional
    public void penalize(long id, String key, Long bookingId, Long slot) {
        record(CreditEvent.noShow(id, key, bookingId, slot));
    }

    @Transactional
    public void checkIn(long id, String key) {
        checkIn(id, key, null, null);
    }

    @Transactional
    public void checkIn(long id, String key, Long bookingId, Long slot) {
        record(CreditEvent.checkIn(id, key, bookingId, slot));
    }

    private void record(CreditEvent event) {
        Account current = required(dao.find(event.userId(), true));
        if (dao.applied(event.eventKey())) return;

        CreditChange change =
                new CreditLedger(current, dao.events(event.userId())).record(event);
        dao.record(change.event(), change.points());
        dao.save(change.account());
        if (change.newlyBlocked())
            dao.enqueue(change.account().blacklistNotice(UUID.randomUUID().toString()));
    }

    @Transactional
    public void block(long id, boolean blocked) {
        Account current = required(dao.find(id, true));
        Account next = current.blocked(blocked);
        if (next.equals(current)) return;
        dao.save(next);
        if (!current.blocked() && next.blocked())
            dao.enqueue(next.blacklistNotice(UUID.randomUUID().toString()));
    }

    private Account required(Account account) {
        if (account == null) throw new ResponseStatusException(NOT_FOUND, "用户不存在");
        return account;
    }

    public PageResult<cn.campus.core.common.dto.Account> page(int page, int size) {
        PageResult<Account> rows = dao.page(page, size);
        return new PageResult<>(
                rows.total(),
                rows.page(),
                rows.size(),
                rows.items().stream().map(Account::view).toList());
    }

    @org.springframework.context.annotation.Bean
    org.springframework.boot.ApplicationRunner admin(
            @org.springframework.beans.factory.annotation.Value("${ADMIN_PASSWORD}") String password) {
        return args -> {
            if (dao.named("admin") == null) register("admin", password, Role.ADMIN);
        };
    }

    public void logout(String bearer) {
        jwt.logout(bearer);
    }

    public List<UserName> names(List<Long> ids) {
        return dao.names(ids);
    }
}
