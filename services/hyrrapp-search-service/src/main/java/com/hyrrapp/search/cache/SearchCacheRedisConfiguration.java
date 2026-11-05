package com.hyrrapp.search.cache;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Spring Redis configuration for HUSP Search Caching (Module 43).
 *
 * <p>Only activates when {@code hyrrapp.search.cache.redis-enabled=true}.
 * In hermetic unit tests or offline environments where Redis is disabled, this configuration
 * remains completely dormant, allowing the service to run purely on local L1 in-memory caching.</p>
 */
@Configuration
@ConditionalOnProperty(name = "hyrrapp.search.cache.redis-enabled", havingValue = "true")
public class SearchCacheRedisConfiguration {

    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        StringRedisTemplate template = new StringRedisTemplate();
        template.setConnectionFactory(connectionFactory);
        return template;
    }
}

