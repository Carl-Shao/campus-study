package cn.campus.reservation.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.client.*;
import cn.campus.core.common.dto.*;
import cn.campus.reservation.dao.*;
import java.util.*;
import org.springframework.stereotype.*;
import org.springframework.web.bind.annotation.*;

@Component
public record BookingJobs(
        ReservationDao dao, ReservationService service, UserClient users, NoticeClient notices) {
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 5000)
    public void expireDue() {
        dao.due(java.time.Instant.now().getEpochSecond()).forEach(service::expire);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3000)
    public void deliver() {
        for (Notice n : dao.pending()) {
            try {
                if (n.kind().equals("PENALTY")) users.penalty(n.userId(), n.eventKey());
                else notices.send(n);
                dao.delivered(n.eventKey());
            } catch (feign.FeignException e) {
                org.slf4j.LoggerFactory.getLogger(BookingJobs.class)
                        .warn("事件 {} 等待重试，HTTP {}", n.eventKey(), e.status());
            }
        }
    }
}
