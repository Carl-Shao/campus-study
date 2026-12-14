package cn.campus.reservation.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "user", url = "${clients.user:http://user:8080}")
public interface UserClient {
  @GetMapping("/internal/users/{id}")
  Account account(@PathVariable("id") long id);

  @PostMapping("/internal/users/{id}/penalties/{key}")
  void penalty(@PathVariable("id") long id, @PathVariable("key") String key);
}
