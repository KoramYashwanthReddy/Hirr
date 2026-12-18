package com.hyrrapp.config.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.CachingConfigurer;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.interceptor.CacheErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.GenericJackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.SslOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.data.redis.connection.RedisPassword;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.util.StringUtils;

import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

@Slf4j
@Configuration
@EnableCaching
@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RedisConfig implements CachingConfigurer {

    /**
     * A serializer contract change must never deserialize an entry written by a
     * previous cache contract. Cache data is derived and TTL-bound, so a v2
     * namespace safely produces cache misses without touching security keys or
     * flushing a Redis database.
     */
    private static final String CACHE_NAMESPACE_PREFIX = "hirr:cache:v2:";

    private final RedisProperties redisProperties;

    @Bean
    @ConditionalOnMissingBean(RedisConnectionFactory.class)
    public LettuceConnectionFactory redisConnectionFactory(
            @Value("${spring.data.redis.host:localhost}") String host,
            @Value("${spring.data.redis.port:6379}") int port,
            @Value("${spring.data.redis.username:}") String username,
            @Value("${spring.data.redis.password:}") String password,
            @Value("${spring.data.redis.database:0}") int database,
            @Value("${spring.data.redis.timeout:2000ms}") Duration timeout,
            @Value("${spring.data.redis.ssl.enabled:false}") boolean sslEnabled,
            @Value("${hyrrapp.redis.ssl.truststore-location:}") String sslTruststoreLocation,
            @Value("${hyrrapp.redis.ssl.truststore-password:}") String sslTruststorePassword,
            @Value("${hyrrapp.redis.ssl.ca-cert-path:}") String sslCaCertPath) {

        RedisStandaloneConfiguration serverConfig = new RedisStandaloneConfiguration(host, port);
        serverConfig.setDatabase(database);
        if (username != null && !username.isBlank()) {
            serverConfig.setUsername(username);
        }
        if (password != null && !password.isBlank()) {
            serverConfig.setPassword(RedisPassword.of(password));
        }

        Duration safeTimeout = timeout != null ? timeout : Duration.ofMillis(2000);

        SocketOptions socketOptions = SocketOptions.builder()
                .connectTimeout(safeTimeout)
                .keepAlive(true)
                .build();

        ClientOptions.Builder clientOptionsBuilder = ClientOptions.builder()
                .socketOptions(socketOptions)
                .autoReconnect(true)
                .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS);

        if (sslEnabled) {
            SslOptions sslOptions = buildRedisSslOptions(sslTruststoreLocation, sslTruststorePassword, sslCaCertPath);
            if (sslOptions != null) {
                clientOptionsBuilder.sslOptions(sslOptions);
            }
        }

        LettuceClientConfiguration.LettuceClientConfigurationBuilder clientConfigBuilder = LettuceClientConfiguration.builder()
                .commandTimeout(safeTimeout)
                .clientOptions(clientOptionsBuilder.build());

        if (sslEnabled) {
            clientConfigBuilder.useSsl();
        }

        LettuceConnectionFactory factory = new LettuceConnectionFactory(serverConfig, clientConfigBuilder.build());
        factory.setValidateConnection(false); // Do not crash startup if Redis is temporarily unreachable
        factory.afterPropertiesSet();

        log.info("Initialized resilient LettuceConnectionFactory connecting to {}:{} (db: {}, timeout: {}ms, ssl: {})",
                host, port, database, safeTimeout.toMillis(), sslEnabled);
        return factory;
    }

    static SslOptions buildRedisSslOptions(String truststoreLocation, String truststorePassword, String caCertPath) {
        try {
            if (StringUtils.hasText(truststoreLocation)) {
                Path path = Path.of(truststoreLocation.trim());
                if (!Files.isReadable(path)) {
                    throw new IllegalStateException("Redis SSL truststore is not readable: " + path);
                }
                SslOptions.Builder builder = SslOptions.builder().jdkSslProvider();
                if (StringUtils.hasText(truststorePassword)) {
                    builder.truststore(path.toFile(), truststorePassword);
                } else {
                    builder.truststore(path.toFile());
                }
                return builder.build();
            }
            if (StringUtils.hasText(caCertPath)) {
                Path caPath = Path.of(caCertPath.trim());
                if (!Files.isReadable(caPath)) {
                    throw new IllegalStateException("Redis SSL CA certificate is not readable: " + caPath);
                }
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
                trustStore.load(null, null);
                try (InputStream is = Files.newInputStream(caPath)) {
                    Collection<? extends Certificate> certs = cf.generateCertificates(is);
                    if (certs.isEmpty()) {
                        throw new IllegalStateException("No X.509 certificates found in Redis CA file: " + caPath);
                    }
                    int idx = 0;
                    for (Certificate cert : certs) {
                        trustStore.setCertificateEntry("redis-ca-" + (idx++), cert);
                    }
                }
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                tmf.init(trustStore);
                return SslOptions.builder()
                        .jdkSslProvider()
                        .trustManager(tmf)
                        .build();
            }
            return null;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to configure Redis SSL options: " + ex.getMessage(), ex);
        }
    }

    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        ObjectMapper redisObjectMapper = RedisObjectMapperFactory.create(objectMapper);

        GenericJackson2JsonRedisSerializer jsonSerializer = new GenericJackson2JsonRedisSerializer(redisObjectMapper);
        StringRedisSerializer stringSerializer = new StringRedisSerializer();

        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);
        template.setValueSerializer(jsonSerializer);
        template.setHashValueSerializer(jsonSerializer);
        template.afterPropertiesSet();

        log.info("Configured RedisTemplate with String key serializer and JSON value serializer.");
        return template;
    }

    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory connectionFactory) {
        return new StringRedisTemplate(connectionFactory);
    }

    @Bean
    public RedisCacheManager cacheManager(RedisConnectionFactory connectionFactory, ObjectMapper objectMapper) {
        ObjectMapper redisObjectMapper = RedisObjectMapperFactory.create(objectMapper);

        GenericJackson2JsonRedisSerializer jsonSerializer = new GenericJackson2JsonRedisSerializer(redisObjectMapper);

        RedisCacheConfiguration defaultConfig = RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofSeconds(redisProperties.getTtl().getDashboardSeconds()))
                .disableCachingNullValues()
                .prefixCacheNameWith(CACHE_NAMESPACE_PREFIX)
                .serializeKeysWith(RedisSerializationContext.SerializationPair.fromSerializer(new StringRedisSerializer()))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(jsonSerializer));

        Map<String, RedisCacheConfiguration> cacheConfigurations = new HashMap<>();
        cacheConfigurations.put("hirr_dashboard", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getDashboardSeconds())));
        cacheConfigurations.put("hirr_jobs", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getJobSeconds())));
        cacheConfigurations.put("hirr_candidates", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getCandidateSeconds())));
        cacheConfigurations.put("hirr_applications", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getDashboardSeconds())));
        cacheConfigurations.put("hirr_interviews", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getAvailabilitySeconds())));
        cacheConfigurations.put("hirr_availability", defaultConfig.entryTtl(Duration.ofSeconds(redisProperties.getTtl().getAvailabilitySeconds())));
        cacheConfigurations.put("hirr_notifications", defaultConfig.entryTtl(Duration.ofSeconds(60)));

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withInitialCacheConfigurations(cacheConfigurations)
                .transactionAware()
                .build();
    }

    @Override
    public CacheErrorHandler errorHandler() {
        return new CustomCacheErrorHandler();
    }
}
