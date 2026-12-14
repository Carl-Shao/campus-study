package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AccountController(AccountService service) {
  @GetMapping("/users/me")
  public Account me(@cn.campus.core.aop.LoginUser long id) {
    return service.account(id);
  }
}
