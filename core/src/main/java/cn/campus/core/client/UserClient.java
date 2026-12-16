package cn.campus.core.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "user")
public interface UserClient {
    @GetMapping("/internal/users/{id}")
    cn.campus.core.common.Result<Account> account(@PathVariable("id") long id);

    @PostMapping("/internal/users/{id}/penalties/{key}")
    void penalty(
            @PathVariable("id") long id,
            @PathVariable("key") String key,
            @RequestParam(value = "bookingId", required = false) Long bookingId,
            @RequestParam(value = "slot", required = false) Long slot);

    @PostMapping("/internal/users/{id}/check-ins/{key}")
    void checkIn(
            @PathVariable("id") long id,
            @PathVariable("key") String key,
            @RequestParam(value = "bookingId", required = false) Long bookingId,
            @RequestParam(value = "slot", required = false) Long slot);

    @PostMapping("/internal/users/names")
    cn.campus.core.common.Result<java.util.List<UserName>> names(
            @RequestBody java.util.List<Long> ids);
}
