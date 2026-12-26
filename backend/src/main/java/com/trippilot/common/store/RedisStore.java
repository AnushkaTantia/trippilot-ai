package com.trippilot.common.store;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;

/** If Redis is down, nothing is cached and nobody is limited, but the application keeps working. */
class RedisStore implements SharedStore {

    private static final Logger log = LoggerFactory.getLogger(RedisStore.class);
    private static final String PREFIX = "trippilot:";

    /** One step in Redis, so a counter can never be left without an expiry time. */
    private static final RedisScript<Long> INCREMENT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('PEXPIRE', KEYS[1], ARGV[1]) end
            return count
            """, Long.class);

    private final StringRedisTemplate redis;

    RedisStore(StringRedisTemplate redis) {
        this.redis = redis;
    }

    @Override
    public Optional<String> get(String key) {
        try {
            return Optional.ofNullable(redis.opsForValue().get(PREFIX + key));
        } catch (DataAccessException e) {
            unavailable(e);
            return Optional.empty();
        }
    }

    @Override
    public void put(String key, String value, Duration timeToLive) {
        try {
            redis.opsForValue().set(PREFIX + key, value, timeToLive);
        } catch (DataAccessException e) {
            unavailable(e);
        }
    }

    @Override
    public long increment(String key, Duration window) {
        try {
            Long count = redis.execute(INCREMENT, List.of(PREFIX + key), Long.toString(window.toMillis()));
            return count == null ? 0 : count;
        } catch (DataAccessException e) {
            unavailable(e);
            return 0;
        }
    }

    private static void unavailable(DataAccessException e) {
        log.warn("Redis is unavailable: {}", e.getClass().getSimpleName());
    }
}
