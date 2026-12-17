package cn.campus.reservation.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.UserClient;
import cn.campus.core.common.dto.Notice;
import cn.campus.reservation.bo.DeliveryEvent;
import cn.campus.reservation.dao.ReservationDao;
import feign.FeignException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
public class BookingJobsTest {

    @Mock
    private ReservationDao dao;

    @Mock
    private ReservationService service;

    @Mock
    private UserClient users;

    @Mock
    private NoticeClient notices;

    private BookingJobs jobs() {
        return new BookingJobs(dao, service, users, notices);
    }

    @Test
    public void expireDueTest() {
        when(dao.due(anyLong())).thenReturn(List.of(1L, 2L));
        jobs().expireDue();
        verify(service).expire(1L);
        verify(service).expire(2L);
    }

    @Test
    public void deliverRoutesAndDeletesTest() {
        DeliveryEvent penalty =
                new DeliveryEvent("booking-1-PENALTY", 1L, "PENALTY", "违约扣分 #1", 1L, 100L);
        DeliveryEvent checkIn =
                new DeliveryEvent("booking-2-CHECK_IN", 2L, "CHECK_IN", "签到成功 #2", 2L, 200L);
        DeliveryEvent reserved =
                new DeliveryEvent("booking-3-RESERVED", 3L, "RESERVED", "预约成功 #3", 3L, 300L);
        when(dao.pending()).thenReturn(List.of(penalty, checkIn, reserved));

        jobs().deliver();

        verify(users).penalty(1L, "booking-1-PENALTY", 1L, 100L);
        verify(users).checkIn(2L, "booking-2-CHECK_IN", 2L, 200L);
        verify(notices).send(new Notice("booking-3-RESERVED", 3L, "RESERVED", "预约成功 #3"));
        verify(dao).delivered("booking-1-PENALTY");
        verify(dao).delivered("booking-2-CHECK_IN");
        verify(dao).delivered("booking-3-RESERVED");
    }

    @Test
    public void deliverRetriesOnFeignFailureTest() {
        DeliveryEvent penalty =
                new DeliveryEvent("booking-1-PENALTY", 1L, "PENALTY", "违约扣分 #1", 1L, 100L);
        when(dao.pending()).thenReturn(List.of(penalty));
        FeignException failure = mock(FeignException.class);
        when(failure.status()).thenReturn(503);
        doThrow(failure).when(users).penalty(1L, "booking-1-PENALTY", 1L, 100L);

        jobs().deliver();

        verify(dao, never()).delivered(anyString());
    }
}
