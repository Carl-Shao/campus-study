package cn.campus.user.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.user.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record AuthController(AccountService service) {
  @PostMapping("/auth/register")
  public void register(@RequestBody cn.campus.user.controller.vo.CredentialsVo body) {
    service.register(body.username(), body.password(), "STUDENT");
  }

  @PostMapping("/auth/login")
  public cn.campus.user.service.dto.LoginDto login(
      @RequestBody cn.campus.user.controller.vo.CredentialsVo body) {
    return new cn.campus.user.service.dto.LoginDto(service.login(body.username(), body.password()));
  }
}
