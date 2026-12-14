package cn.campus.reservation.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "notification", url = "${clients.notification:http://notification:8080}")
public interface NoticeClient {
  @PostMapping("/internal/notices")
  void send(@RequestBody Notice notice);
}
