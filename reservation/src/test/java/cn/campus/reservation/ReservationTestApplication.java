package cn.campus.reservation;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import cn.campus.reservation.controller.InternalReservationController;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(
        basePackages = "cn.campus.reservation",
        excludeFilters = {
            @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = App.class),
            @ComponentScan.Filter(
                    type = FilterType.ASSIGNABLE_TYPE,
                    classes = InternalReservationController.class)
        })
@EnableFeignClients(clients = {NoticeClient.class, UserClient.class, SeatClient.class})
public class ReservationTestApplication {}
