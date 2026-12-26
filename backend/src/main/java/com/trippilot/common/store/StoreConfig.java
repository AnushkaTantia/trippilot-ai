package com.trippilot.common.store;

import java.time.Clock;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

@Configuration
class StoreConfig {

    @Bean
    SharedStore sharedStore(@Value("${trippilot.redis.enabled:false}") boolean redisEnabled,
            ObjectProvider<StringRedisTemplate> redis, Clock clock) {
        return redisEnabled ? new RedisStore(redis.getObject()) : new MemoryStore(clock);
    }
}
