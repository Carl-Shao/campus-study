package cn.campus.core.config;

import cn.campus.core.util.JwtUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class JwtConfig {
    @Bean
    public JwtUtil jwtUtil(@Value("${JWT_SECRET}") String key, cn.campus.core.util.RedisUtil redis) {
        return new JwtUtil(key, redis);
    }
}
