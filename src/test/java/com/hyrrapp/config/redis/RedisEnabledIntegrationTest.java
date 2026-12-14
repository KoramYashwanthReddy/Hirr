package com.hyrrapp.config.redis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.jobs.dto.JobDetailDto;

import java.time.LocalDateTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "app.redis.enabled=true",
        "hyrrapp.redis.enabled=true",
        "spring.data.redis.host=127.0.0.1",
        "spring.data.redis.port=${TEST_REDIS_PORT}",
        "spring.data.redis.username=default",
        "spring.data.redis.password=${TEST_REDIS_PASSWORD}",
        "management.health.redis.enabled=true",
        "hyrrapp.mail.enabled=false"
})
@ActiveProfiles("test")
@EnabledIfSystemProperty(named = "TEST_REDIS_PORT", matches = "[0-9]+")
@EnabledIfSystemProperty(named = "TEST_REDIS_PASSWORD", matches = ".+")
class RedisEnabledIntegrationTest {
    @Autowired RedisConnectionFactory factory;
    @Autowired RedisTemplate<String, Object> objects;
    @Autowired StringRedisTemplate strings;
    @Autowired CacheManager caches;
    @Autowired CacheService cacheService;
    @Autowired RateLimitService rateLimitService;
    @Autowired PlatformTransactionManager transactionManager;

    @Test
    void authenticatedBeansReadWriteAndInvalidate() {
        assertThat(factory).isInstanceOf(LettuceConnectionFactory.class);
        assertThat(factory.getConnection().ping()).isEqualToIgnoringCase("PONG");
        String key = "hirr:it:" + UUID.randomUUID();
        try {
            strings.opsForValue().set(key, "value", Duration.ofSeconds(30));
            assertThat(strings.opsForValue().get(key)).isEqualTo("value");
            assertThat(strings.getExpire(key)).isPositive();
            objects.opsForValue().set(key + ":object", "object", Duration.ofSeconds(30));
            assertThat(objects.opsForValue().get(key + ":object")).isEqualTo("object");
            Cache cache = caches.getCache("hirr_jobs");
            assertThat(cache).isNotNull();
            cache.putIfAbsent(key, "cached");
            assertThat(cache.get(key, String.class)).isEqualTo("cached");
            assertThat(cache.evictIfPresent(key)).isTrue();
            assertThat(cache.get(key)).isNull();
            cache.putIfAbsent(key, "cached-again");
            assertThat(cache.invalidate()).isTrue();
            assertThat(cache.get(key)).isNull();
        } finally {
            strings.delete(key);
            strings.delete(key + ":object");
        }
    }

    @Test
    void rejectedNoevictionWriteDoesNotPermitRateLimitBypass() {
        String key = "hirr:it:oom:" + UUID.randomUUID();
        try {
            assertThat(cacheService.setString(key, "x".repeat(20 * 1024 * 1024), 30)).isFalse();
            assertThat(strings.hasKey(key)).isFalse();
            assertThat(rateLimitService.tryConsume("login", key, 5)).isFalse();
        } finally {
            strings.delete(key);
        }
    }

    @Test
    void preservesActualJobDetailAndPagedResponseCacheContracts() {
        JobDetailDto detail = JobDetailDto.builder()
                .id(42L)
                .companyId(7L)
                .title("Backend Engineer")
                .createdAt(LocalDateTime.of(2026, 12, 2, 10, 30))
                .skillsList(new ArrayList<>(List.of("Java", "Redis")))
                .build();
        PageResponse<JobDetailDto> response = PageResponse.<JobDetailDto>builder()
                .content(new ArrayList<>(List.of(detail)))
                .page(0)
                .size(20)
                .totalElements(1)
                .totalPages(1)
                .first(true)
                .last(true)
                .build();
        String directKey = "hirr:jobs:public:contract:" + UUID.randomUUID();
        String cacheKey = "contract:" + UUID.randomUUID();
        try {
            assertThat(cacheService.set(directKey, detail, 30)).isTrue();
            assertThat(cacheService.get(directKey, JobDetailDto.class))
                    .hasValueSatisfying(restored -> {
                        assertThat(restored.getCompanyId()).isEqualTo(7L);
                        assertThat(restored.getCreatedAt()).isEqualTo(detail.getCreatedAt());
                        assertThat(restored.getSkillsList()).containsExactly("Java", "Redis");
                    });

            Cache cache = caches.getCache("hirr_jobs");
            assertThat(cache).isNotNull();
            cache.put(cacheKey, response);
            PageResponse<?> restored = cache.get(cacheKey, PageResponse.class);
            assertThat(restored).isNotNull();
            assertThat(restored.getContent()).hasSize(1);
            assertThat(restored.getContent().getFirst()).isInstanceOf(JobDetailDto.class);
            assertThat(((JobDetailDto) restored.getContent().getFirst()).getCreatedAt())
                    .isEqualTo(detail.getCreatedAt());
            assertThat(cache.evictIfPresent(cacheKey)).isTrue();
            assertThat(cache.get(cacheKey)).isNull();
        } finally {
            strings.delete(directKey);
            Cache cache = caches.getCache("hirr_jobs");
            if (cache != null) {
                cache.evict(cacheKey);
            }
        }
    }

    @Test
    void transactionAwareCachePublishesOnlyAfterCommitAndDiscardsRollback() {
        Cache cache = caches.getCache("hirr_jobs");
        assertThat(cache).isNotNull();
        TransactionTemplate transaction = new TransactionTemplate(transactionManager);
        String committedKey = "transaction:commit:" + UUID.randomUUID();
        String rolledBackKey = "transaction:rollback:" + UUID.randomUUID();
        try {
            transaction.executeWithoutResult(status -> {
                cache.put(committedKey, JobDetailDto.builder().id(71L).title("committed").build());
                assertThat(cache.get(committedKey)).isNull();
            });
            assertThat(cache.get(committedKey, JobDetailDto.class)).isNotNull();

            transaction.executeWithoutResult(status -> {
                cache.put(rolledBackKey, JobDetailDto.builder().id(72L).title("rolled-back").build());
                status.setRollbackOnly();
            });
            assertThat(cache.get(rolledBackKey)).isNull();

            transaction.executeWithoutResult(status -> cache.evict(committedKey));
            assertThat(cache.get(committedKey)).isNull();
        } finally {
            cache.evict(committedKey);
            cache.evict(rolledBackKey);
        }
    }

    @Test
    void rejectsInvalidAndMissingAclCredentialsThroughSpringConnectionFactory() {
        assertThat(factory).isInstanceOf(LettuceConnectionFactory.class);
        assertThat(((LettuceConnectionFactory) factory).getStandaloneConfiguration().getDatabase()).isZero();

        assertThatThrownBy(() -> ping("invalid-user", System.getProperty("TEST_REDIS_PASSWORD")))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> ping("default", "invalid-password"))
                .isInstanceOf(RuntimeException.class);
        assertThatThrownBy(() -> ping(null, null)).isInstanceOf(RuntimeException.class);
    }

    private void ping(String username, String password) {
        RedisStandaloneConfiguration configuration = new RedisStandaloneConfiguration("127.0.0.1",
                Integer.parseInt(System.getProperty("TEST_REDIS_PORT")));
        configuration.setDatabase(0);
        if (username != null) {
            configuration.setUsername(username);
        }
        if (password != null) {
            configuration.setPassword(RedisPassword.of(password));
        }
        LettuceConnectionFactory candidate = new LettuceConnectionFactory(configuration);
        candidate.afterPropertiesSet();
        try {
            candidate.getConnection().ping();
        } finally {
            candidate.destroy();
        }
    }
}
