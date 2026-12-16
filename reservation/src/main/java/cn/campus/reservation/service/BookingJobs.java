package cn.campus.reservation.service;

import static org.springframework.http.HttpStatus.*;

import cn.campus.core.client.*;
import cn.campus.core.common.dto.*;
import cn.campus.reservation.bo.DeliveryEvent;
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
        for (DeliveryEvent event : dao.pending()) {
            try {
                if (event.isPenalty())
                    users.penalty(
                            event.userId(),
                            event.eventKey(),
                            event.bookingId(),
                            event.slot());
                else if (event.isCheckIn())
                    users.checkIn(
                            event.userId(),
                            event.eventKey(),
                            event.bookingId(),
                            event.slot());
                else notices.send(event.notice());
                dao.delivered(event.eventKey());
            } catch (feign.FeignException e) {
                org.slf4j.LoggerFactory.getLogger(BookingJobs.class)
                        .warn("事件 {} 等待重试，HTTP {}", event.eventKey(), e.status());
            }
        }
    }
}
