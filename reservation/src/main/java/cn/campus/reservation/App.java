package cn.campus.reservation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.cloud.openfeign.EnableFeignClients(
    clients = {
      cn.campus.core.client.NoticeClient.class,
      cn.campus.core.client.UserClient.class,
      cn.campus.core.client.SeatClient.class
    })
@org.springframework.scheduling.annotation.EnableScheduling
public class App {
    public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
