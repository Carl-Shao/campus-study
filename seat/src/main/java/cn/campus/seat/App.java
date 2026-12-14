package cn.campus.seat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@org.springframework.context.annotation.Import({
  cn.campus.core.config.CampusMvc.class,
  cn.campus.core.config.AdminAuditConfig.class
})
@SpringBootApplication
@org.springframework.cloud.openfeign.EnableFeignClients
public class App {
  public static void main(String[] args) {
    SpringApplication.run(App.class, args);
  }
}
