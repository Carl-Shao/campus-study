package cn.campus.core.config;

import cn.campus.core.util.RedisUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.core.StringRedisTemplate;

@AutoConfiguration
public class RedisConfig {
    @Bean
    public RedisUtil redisUtil(StringRedisTemplate redis, ObjectMapper json) {
        return new RedisUtil(redis, json);
    }
}
