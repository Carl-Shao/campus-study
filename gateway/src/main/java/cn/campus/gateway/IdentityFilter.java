package cn.campus.gateway;

import cn.campus.core.common.dto.Identity;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.*;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@org.springframework.core.annotation.Order(-100)
@Component
public class IdentityFilter implements GlobalFilter {
  private final WebClient user;

  public IdentityFilter(
      WebClient.Builder builder, @Value("${clients.user:http://user:8080}") String url) {
    this.user = builder.baseUrl(url).build();
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
    Route route = exchange.getRequiredAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
    var request =
        exchange
            .getRequest()
            .mutate()
            .headers(
                h -> {
                  h.remove(cn.campus.core.aop.LoginUser.HEADER);
                  h.remove("X-Role");
                })
            .build();
    if (route.getId().equals("auth"))
      return chain.filter(exchange.mutate().request(request).build());
    String token = request.getHeaders().getFirst("Authorization");
    if (token == null) return reject(exchange, HttpStatus.UNAUTHORIZED);
    return user.get()
        .uri("/internal/identity")
        .header("Authorization", token)
        .retrieve()
        .bodyToMono(Identity.class)
        .flatMap(
            id -> {
              if (route.getId().startsWith("admin-") && !"ADMIN".equals(id.role()))
                return reject(exchange, HttpStatus.FORBIDDEN);
              var trusted =
                  request
                      .mutate()
                      .headers(
                          h -> {
                            h.remove("Authorization");
                            h.set(cn.campus.core.aop.LoginUser.HEADER, String.valueOf(id.id()));
                          })
                      .build();
              return chain.filter(exchange.mutate().request(trusted).build());
            })
        .onErrorResume(
            WebClientResponseException.class,
            e ->
                reject(
                    exchange,
                    e.getStatusCode().value() == 401
                        ? HttpStatus.UNAUTHORIZED
                        : HttpStatus.SERVICE_UNAVAILABLE))
        .onErrorResume(
            WebClientRequestException.class, e -> reject(exchange, HttpStatus.SERVICE_UNAVAILABLE));
  }

  private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status) {
    exchange.getResponse().setStatusCode(status);
    return exchange.getResponse().setComplete();
  }
}
