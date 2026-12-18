package com.hyrrapp.search.cache;

import io.lettuce.core.ClientOptions;
import io.lettuce.core.SslOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.StringUtils;

import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collection;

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

    @Bean
    public LettuceClientConfigurationBuilderCustomizer searchRedisSslCustomizer(
            @Value("${spring.data.redis.ssl.enabled:false}") boolean sslEnabled,
            @Value("${hyrrapp.search.cache.redis-ssl-truststore-path:}") String truststorePath,
            @Value("${hyrrapp.search.cache.redis-ssl-truststore-password:}") String truststorePassword,
            @Value("${hyrrapp.search.cache.redis-ssl-ca-cert-path:}") String caCertPath) {
        return builder -> {
            if (!sslEnabled) {
                return;
            }
            builder.useSsl();
            SslOptions sslOptions = buildSslOptions(truststorePath, truststorePassword, caCertPath);
            if (sslOptions != null) {
                builder.clientOptions(ClientOptions.builder().sslOptions(sslOptions).build());
            }
        };
    }

    static SslOptions buildSslOptions(String truststorePath, String truststorePassword, String caCertPath) {
        try {
            if (StringUtils.hasText(truststorePath)) {
                Path path = Path.of(truststorePath.trim());
                if (!Files.isReadable(path)) {
                    throw new IllegalStateException("Search Redis SSL truststore is not readable: " + path);
                }
                SslOptions.Builder sslBuilder = SslOptions.builder().jdkSslProvider();
                if (StringUtils.hasText(truststorePassword)) {
                    sslBuilder.truststore(path.toFile(), truststorePassword);
                } else {
                    sslBuilder.truststore(path.toFile());
                }
                return sslBuilder.build();
            }
            if (StringUtils.hasText(caCertPath)) {
                Path caPath = Path.of(caCertPath.trim());
                if (!Files.isReadable(caPath)) {
                    throw new IllegalStateException("Search Redis SSL CA certificate is not readable: " + caPath);
                }
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
                trustStore.load(null, null);
                try (InputStream is = Files.newInputStream(caPath)) {
                    Collection<? extends Certificate> certs = cf.generateCertificates(is);
                    if (certs.isEmpty()) {
                        throw new IllegalStateException("No X.509 certificates found in Search Redis CA file: " + caPath);
                    }
                    int idx = 0;
                    for (Certificate cert : certs) {
                        trustStore.setCertificateEntry("search-redis-ca-" + (idx++), cert);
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
            throw new IllegalStateException("Failed to configure Search Redis SSL options: " + ex.getMessage(), ex);
        }
    }
}
