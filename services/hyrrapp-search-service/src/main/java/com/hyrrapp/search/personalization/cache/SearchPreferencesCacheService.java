package com.hyrrapp.search.personalization.cache;

import com.hyrrapp.search.personalization.dto.SearchPreferencesDto;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;

/**
 * User-scoped Redis cache service for search preferences (Module 71).
 * <p>
 * Ensures sub-millisecond retrieval of user preferences during search orchestration.
 * Invalidation is immediate upon any preference modification or reset.
 * Redis outages fall back safely to PostgreSQL without interrupting searches.
 */
@Slf4j
@Service
public class SearchPreferencesCacheService {

    private static final String KEY_PREFIX = "husp:search:prefs:user:";
    private static final Duration DEFAULT_TTL = Duration.ofHours(1);

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    public Optional<SearchPreferencesDto> get(Long userId) {
        if (redisTemplate == null || userId == null) {
            return Optional.empty();
        }
        try {
            String key = buildKey(userId);
            Object cached = redisTemplate.opsForValue().get(key);
            if (cached instanceof SearchPreferencesDto dto) {
                log.debug("Preferences cache HIT for user [{}]", userId);
                return Optional.of(dto);
            }
        } catch (Exception ex) {
            log.warn("Redis unavailable during search preferences retrieval for user [{}]: {}", userId, ex.getMessage());
        }
        return Optional.empty();
    }

    public void put(Long userId, SearchPreferencesDto dto) {
        if (redisTemplate == null || userId == null || dto == null) {
            return;
        }
        try {
            String key = buildKey(userId);
            redisTemplate.opsForValue().set(key, dto, DEFAULT_TTL);
            log.debug("Preferences cached for user [{}] with TTL {}", userId, DEFAULT_TTL);
        } catch (Exception ex) {
            log.warn("Redis unavailable while caching search preferences for user [{}]: {}", userId, ex.getMessage());
        }
    }

    public void evict(Long userId) {
        if (redisTemplate == null || userId == null) {
            return;
        }
        try {
            String key = buildKey(userId);
            redisTemplate.delete(key);
            log.debug("Preferences cache EVICTED for user [{}]", userId);
        } catch (Exception ex) {
            log.warn("Redis unavailable while evicting search preferences for user [{}]: {}", userId, ex.getMessage());
        }
    }

    private String buildKey(Long userId) {
        return KEY_PREFIX + userId;
    }
}

