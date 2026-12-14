package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AdminAccountController(AccountService service) {
  @PutMapping("/admin/users/{id}/blacklist")
  public void block(@PathVariable long id, @RequestParam boolean blocked) {
    service.block(id, blocked);
  }
}
