package cn.campus.notification.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.notification.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record NoticeController(NoticeService service) {
  @GetMapping("/notifications")
  public List<Notice> mine(@cn.campus.core.aop.LoginUser long id) {
    return service.forStudent(id);
  }
}
