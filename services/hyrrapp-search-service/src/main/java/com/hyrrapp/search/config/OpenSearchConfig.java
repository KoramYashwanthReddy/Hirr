package com.hyrrapp.search.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManager;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.ClientTlsStrategyBuilder;
import org.apache.hc.client5.http.ssl.HttpsSupport;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.http.nio.ssl.TlsStrategy;
import org.apache.hc.core5.ssl.SSLContexts;
import org.opensearch.client.json.jackson.JacksonJsonpMapper;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5Transport;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@Configuration
@EnableConfigurationProperties(OpenSearchProperties.class)
public class OpenSearchConfig {

    @Bean
    @ConditionalOnProperty(prefix = "hyrrapp.search.opensearch", name = "enabled", havingValue = "true")
    public OpenSearchClient openSearchClient(OpenSearchProperties properties, ObjectMapper objectMapper) throws URISyntaxException {
        HttpHost[] hosts = parseHosts(properties);
        log.info("Initializing OpenSearch Java 2.x Client connecting to {} host(s) (tlsEnabled={})",
                hosts.length, properties.isTlsEnabled());

        ApacheHttpClient5TransportBuilder builder = ApacheHttpClient5TransportBuilder.builder(hosts);
        builder.setMapper(new JacksonJsonpMapper(objectMapper));

        builder.setRequestConfigCallback(requestConfigBuilder -> requestConfigBuilder
                .setConnectTimeout(properties.getConnectionTimeoutMs(), TimeUnit.MILLISECONDS)
                .setResponseTimeout(properties.getSocketTimeoutMs(), TimeUnit.MILLISECONDS)
        );

        boolean useTls = properties.isTlsEnabled() || hasHttpsHost(hosts);
        SSLContext sslContext = useTls ? buildSslContext(properties) : null;

        builder.setHttpClientConfigCallback(httpClientBuilder -> {
            httpClientBuilder.disableContentCompression();

            PoolingAsyncClientConnectionManagerBuilder cmBuilder = PoolingAsyncClientConnectionManagerBuilder.create()
                    .setMaxConnTotal(properties.getMaxConnections())
                    .setMaxConnPerRoute(properties.getMaxConnectionsPerRoute());

            if (sslContext != null) {
                ClientTlsStrategyBuilder tlsBuilder = ClientTlsStrategyBuilder.create()
                        .setSslContext(sslContext);
                if (properties.isHostnameVerification()) {
                    tlsBuilder.setHostnameVerifier(HttpsSupport.getDefaultHostnameVerifier());
                }
                TlsStrategy tlsStrategy = tlsBuilder.build();
                cmBuilder.setTlsStrategy(tlsStrategy);
            }

            PoolingAsyncClientConnectionManager connectionManager = cmBuilder.build();
            httpClientBuilder.setConnectionManager(connectionManager);

            if (StringUtils.hasText(properties.getUsername())) {
                BasicCredentialsProvider credentialsProvider = new BasicCredentialsProvider();
                char[] passwordChars = properties.getPassword() != null
                        ? properties.getPassword().toCharArray()
                        : new char[0];
                for (HttpHost host : hosts) {
                    credentialsProvider.setCredentials(
                            new AuthScope(host),
                            new UsernamePasswordCredentials(properties.getUsername(), passwordChars)
                    );
                }
                httpClientBuilder.setDefaultCredentialsProvider(credentialsProvider);
            }

            return httpClientBuilder;
        });

        ApacheHttpClient5Transport transport = builder.build();
        return new OpenSearchClient(transport);
    }

    static HttpHost[] parseHosts(OpenSearchProperties properties) throws URISyntaxException {
        if (!StringUtils.hasText(properties.getHosts())) {
            throw new IllegalStateException("hyrrapp.search.opensearch.hosts must not be blank when OpenSearch is enabled");
        }
        String[] rawHosts = properties.getHosts().split(",");
        List<HttpHost> parsed = new ArrayList<>();
        for (String raw : rawHosts) {
            String trimmed = raw.trim();
            if (trimmed.isEmpty()) {
                continue;
            }
            HttpHost host = HttpHost.create(trimmed);
            if (properties.isTlsEnabled() && !"https".equalsIgnoreCase(host.getSchemeName())) {
                throw new IllegalStateException(
                        "OpenSearch TLS is enabled, so all configured hosts must use the https:// scheme (found: " + host.getSchemeName() + ")"
                );
            }
            parsed.add(host);
        }
        if (parsed.isEmpty()) {
            throw new IllegalStateException("At least one valid OpenSearch host must be configured");
        }
        return parsed.toArray(HttpHost[]::new);
    }

    private static boolean hasHttpsHost(HttpHost[] hosts) {
        for (HttpHost host : hosts) {
            if ("https".equalsIgnoreCase(host.getSchemeName())) {
                return true;
            }
        }
        return false;
    }

    static SSLContext buildSslContext(OpenSearchProperties properties) {
        try {
            if (StringUtils.hasText(properties.getSslTruststorePath())) {
                Path truststorePath = Path.of(properties.getSslTruststorePath().trim());
                if (!Files.isReadable(truststorePath)) {
                    throw new IllegalStateException("OpenSearch SSL truststore is not readable: " + truststorePath);
                }
                KeyStore trustStore = KeyStore.getInstance(
                        StringUtils.hasText(properties.getSslTruststoreType())
                                ? properties.getSslTruststoreType().trim()
                                : "PKCS12");
                char[] password = properties.getSslTruststorePassword() != null
                        ? properties.getSslTruststorePassword().toCharArray()
                        : new char[0];
                try (InputStream is = Files.newInputStream(truststorePath)) {
                    trustStore.load(is, password);
                }
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                tmf.init(trustStore);
                SSLContext context = SSLContext.getInstance("TLS");
                context.init(null, tmf.getTrustManagers(), null);
                return context;
            }

            if (StringUtils.hasText(properties.getSslCaCertPath())) {
                Path caPath = Path.of(properties.getSslCaCertPath().trim());
                if (!Files.isReadable(caPath)) {
                    throw new IllegalStateException("OpenSearch SSL CA certificate is not readable: " + caPath);
                }
                CertificateFactory cf = CertificateFactory.getInstance("X.509");
                KeyStore trustStore = KeyStore.getInstance(KeyStore.getDefaultType());
                trustStore.load(null, null);
                try (InputStream is = Files.newInputStream(caPath)) {
                    Collection<? extends Certificate> certs = cf.generateCertificates(is);
                    if (certs.isEmpty()) {
                        throw new IllegalStateException("No X.509 certificates found in OpenSearch CA file: " + caPath);
                    }
                    int idx = 0;
                    for (Certificate cert : certs) {
                        trustStore.setCertificateEntry("opensearch-ca-" + (idx++), cert);
                    }
                }
                TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
                tmf.init(trustStore);
                SSLContext context = SSLContext.getInstance("TLS");
                context.init(null, tmf.getTrustManagers(), null);
                return context;
            }

            return SSLContexts.createDefault();
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to initialize OpenSearch SSLContext: " + ex.getMessage(), ex);
        }
    }
}
