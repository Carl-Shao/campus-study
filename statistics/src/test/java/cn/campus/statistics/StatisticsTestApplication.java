package cn.campus.statistics;

import cn.campus.core.client.BookingClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(
        basePackages = "cn.campus.statistics",
        excludeFilters =
                @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = App.class))
@EnableFeignClients(clients = {BookingClient.class, UserClient.class, SeatClient.class})
public class StatisticsTestApplication {}
