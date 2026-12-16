package cn.campus.reservation;

import cn.campus.core.client.NoticeClient;
import cn.campus.core.client.SeatClient;
import cn.campus.core.client.UserClient;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@org.springframework.cloud.openfeign.EnableFeignClients(
    clients = {
      NoticeClient.class,
      UserClient.class,
      SeatClient.class
    })
@org.springframework.scheduling.annotation.EnableScheduling
public class App {
    public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
