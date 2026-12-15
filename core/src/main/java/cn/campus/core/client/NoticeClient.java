package cn.campus.core.client;

import cn.campus.core.common.dto.*;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "notification")
public interface NoticeClient {
    @PostMapping("/internal/notices")
    void send(@RequestBody Notice notice);
}
