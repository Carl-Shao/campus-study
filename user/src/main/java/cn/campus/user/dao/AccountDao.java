package cn.campus.user.dao;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.bo.*;
import cn.campus.user.mapper.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@Component
public final class AccountDao {
  private final AccountMapper db;

  public AccountDao(AccountMapper db) {
    this.db = db;
  }

  public Account require(long id, boolean lock) {
    var account = lock ? db.lock(id) : db.get(id);
    if (account == null) throw new ResponseStatusException(NOT_FOUND);
    return account.view();
  }

  public void change(Account old, CreditPolicy next) {
    db.save(old.id(), next.credit(), next.blocked());
    if (!old.blocked() && next.blocked()) {
      db.enqueue(new Notice(UUID.randomUUID().toString(), old.id(), "BLACKLIST", "账号已列入黑名单"));
    }
  }

  public void create(String name, String hash, String role) {
    db.create(name, hash, role);
  }

  public String hash(String name) {
    return db.hash(name);
  }

  public Account named(String name) {
    var row = db.named(name);
    return row == null ? null : row.view();
  }

  public void openSession(String token, String name, long expires) {
    db.session(token, db.named(name).id(), expires);
  }

  public Identity identify(String token, long now) {
    return db.identify(token, now);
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
}
