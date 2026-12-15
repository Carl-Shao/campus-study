package cn.campus.user.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.client.*;
import cn.campus.core.common.dto.*;
import cn.campus.user.dao.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@Component
public record NoticeDelivery(AccountDao dao, NoticeClient notices) {
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 5000)
    public void flush() {
        for (Notice n : dao.pending()) {
            notices.send(n);
            dao.delivered(n.eventKey());
        }
    }
}
