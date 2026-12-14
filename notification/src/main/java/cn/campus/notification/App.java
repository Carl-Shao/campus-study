package cn.campus.notification;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.context.annotation.Import(cn.campus.core.config.CampusMvc.class)
@SpringBootApplication
@org.springframework.cloud.openfeign.EnableFeignClients
public class App {
  public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
