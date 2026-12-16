package cn.campus.statistics;

import cn.campus.core.client.BookingClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.cloud.openfeign.EnableFeignClients(
    clients = {
      BookingClient.class,
      UserClient.class,
      SeatClient.class
    })
public class App {
    public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
