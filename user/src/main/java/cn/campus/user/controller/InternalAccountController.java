package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record InternalAccountController(AccountService service) {
  @GetMapping("/internal/identity")
  public Identity identity(@RequestHeader("Authorization") String bearer) {
    return service.identity(bearer);
  }

  @GetMapping("/internal/users/{id}")
  public Account account(@PathVariable long id) {
    return service.account(id);
  }

  @PostMapping("/internal/users/{id}/penalties/{key}")
  public void penalty(@PathVariable long id, @PathVariable String key) {
    service.penalize(id, key);
  }
}
