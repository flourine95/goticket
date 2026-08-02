package com.goticket.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.GenericJacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Redis configuration.
 *
 * <p>Uses {@link GenericJacksonJsonRedisSerializer} — the Jackson 3-based serializer
 * introduced in Spring Data Redis 4.0, replacing the deprecated
 * {@code GenericJackson2JsonRedisSerializer} (Jackson 2).
 *
 * <p>{@code JsonMapper.shared()} is the Jackson 3 equivalent of {@code new ObjectMapper()}.
 * It supports {@code java.time.Instant} and other JSR-310 types natively without
 * any additional module registration.
 */
@Configuration
public class RedisConfig {

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        GenericJacksonJsonRedisSerializer jsonSerializer =
                new GenericJacksonJsonRedisSerializer(JsonMapper.shared());

        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        template.setKeySerializer(RedisSerializer.string());
        template.setValueSerializer(jsonSerializer);
        template.setHashKeySerializer(RedisSerializer.string());
        template.setHashValueSerializer(jsonSerializer);

        template.afterPropertiesSet();
        return template;
    }
}
