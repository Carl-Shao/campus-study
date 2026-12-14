package cn.campus.user.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.bo.*;
import cn.campus.user.dao.*;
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

  public AccountService(AccountDao dao) {
    this.dao = dao;
  }

  public void register(String name, String password, String role) {
    if ("admin".equals(name) && !"ADMIN".equals(role))
      throw new ResponseStatusException(CONFLICT, "用户名已保留");
    if (name == null
        || !name.matches("[A-Za-z0-9_]{3,32}")
        || password == null
        || password.length() < 8
        || password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72)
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
    String token = UUID.randomUUID().toString();
    dao.openSession(token, name, System.currentTimeMillis() + 86400000L);
    return token;
  }

  public Identity identity(String bearer) {
    if (!bearer.startsWith("Bearer ")) throw new ResponseStatusException(UNAUTHORIZED);
    Identity id = dao.identify(bearer.substring(7), System.currentTimeMillis());
    if (id == null) throw new ResponseStatusException(UNAUTHORIZED);
    return id;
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
  @cn.campus.core.aop.AuditAction("account.blacklist")
  public void block(long id, boolean blocked) {
    Account old = dao.require(id, true);
    dao.change(old, new CreditPolicy(old.credit(), blocked));
  }

  @org.springframework.context.annotation.Bean
  org.springframework.boot.ApplicationRunner admin(
      @org.springframework.beans.factory.annotation.Value("${ADMIN_PASSWORD}") String password) {
    return args -> {
      if (dao.named("admin") == null) register("admin", password, "ADMIN");
    };
  }
}
