package cn.campus.user.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.PageResult;
import cn.campus.core.common.dto.*;
import cn.campus.core.util.JwtUtil;
import cn.campus.user.bo.*;
import cn.campus.user.dao.*;

import java.nio.charset.StandardCharsets;
import java.util.*;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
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

    public Account account(long id) {
        return dao.require(id, false);
    }

    @Transactional
    public void penalize(long id, String key) {
        Account old = dao.require(id, true);
        if (!dao.recordPenaltyOnce(key, id)) return;
        dao.change(old, new CreditPolicy(old.credit(), old.blocked()).recordNoShow());
    }

    @Transactional
    public void block(long id, boolean blocked) {
        Account old = dao.require(id, true);
        dao.change(old, new CreditPolicy(old.credit(), blocked));
    }

    @org.springframework.context.annotation.Bean
    org.springframework.boot.ApplicationRunner admin(
            @org.springframework.beans.factory.annotation.Value("${ADMIN_PASSWORD}") String password) {
        return args -> {
            if (dao.named("admin") == null) register("admin", password, Role.ADMIN);
        };
    }

    public PageResult<Account> page(int page, int size) {
        return dao.page(page, size);
    }

    public void logout(String bearer) {
        jwt.logout(bearer);
    }

    public List<UserName> names(List<Long> ids) {
        return dao.names(ids);
    }
}
