package com.hyrrapp.config.redis;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class RedisStartupLogger implements CommandLineRunner {

    private final boolean redisEnabled;

    public RedisStartupLogger(@Value("${app.redis.enabled:false}") boolean redisEnabled) {
        this.redisEnabled = redisEnabled;
    }

    @Override
    public void run(String... args) {
        if (redisEnabled) {
            log.info("Redis integration is enabled (app.redis.enabled=true). Redis connection initialized.");
        } else {
            log.info("Redis integration is disabled for the current profile (app.redis.enabled=false). Operating in Development / In-Memory mode.");
        }
    }
}
