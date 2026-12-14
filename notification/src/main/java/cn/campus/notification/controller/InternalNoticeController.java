package cn.campus.notification.controller;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.common.dto.*;
import cn.campus.notification.service.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@RestController
public record InternalNoticeController(NoticeService service) {
  @PostMapping("/internal/notices")
  public void deliver(@RequestBody Notice n) {
    service.deliver(n);
  }
}
