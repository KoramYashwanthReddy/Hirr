package com.hyrrapp.common.communication;

import com.hyrrapp.common.observability.metrics.InternalCommunicationMetrics;
import com.hyrrapp.config.CorrelationContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.stream.Collectors;

/**
 * Enterprise factory producing timeout-governed, correlation-aware,
 * authenticated, and instrumented RestClient instances for internal service communication (Module 05).
 */
@Slf4j
@Component
public class InternalRestClientFactory {

    private final InternalServiceProperties properties;
    private final InternalServiceEndpointResolver endpointResolver;
    private final InternalCommunicationMetrics metrics;

    public InternalRestClientFactory(InternalServiceProperties properties, InternalServiceEndpointResolver endpointResolver) {
        this(properties, endpointResolver, null);
    }

    @Autowired
    public InternalRestClientFactory(
            InternalServiceProperties properties,
            InternalServiceEndpointResolver endpointResolver,
            @Autowired(required = false) InternalCommunicationMetrics metrics) {
        this.properties = properties;
        this.endpointResolver = endpointResolver;
        this.metrics = metrics;
    }

    /**
     * Builds a configured RestClient targeting the specified service.
     *
     * @param targetService service identifier (e.g. "auth", "company", "jobs", "billing", "notification")
     * @return preconfigured RestClient instance
     */
    public RestClient createClient(String targetService) {
        return createClient(targetService, null, null);
    }

    /**
     * Builds a configured RestClient targeting the specified service with optional route-specific timeouts.
     *
     * @param targetService service identifier (e.g. "auth", "company", "jobs", "billing", "notification")
     * @param overrideConnectTimeoutMs optional route-specific connect timeout
     * @param overrideReadTimeoutMs optional route-specific read timeout
     * @return preconfigured RestClient instance
     */
    public RestClient createClient(String targetService, Integer overrideConnectTimeoutMs, Integer overrideReadTimeoutMs) {
        String baseUrl = endpointResolver.resolveEndpoint(targetService);

        int connectTimeout = properties.getDefaultConnectTimeoutMs();
        int readTimeout = properties.getDefaultReadTimeoutMs();

        InternalServiceProperties.ServiceEndpointConfig customConfig = properties.getEndpoints().get(targetService.toLowerCase());
        if (customConfig != null) {
            if (customConfig.getConnectTimeoutMs() != null) {
                connectTimeout = customConfig.getConnectTimeoutMs();
            }
            if (customConfig.getReadTimeoutMs() != null) {
                readTimeout = customConfig.getReadTimeoutMs();
            }
        }

        if (overrideConnectTimeoutMs != null && overrideConnectTimeoutMs > 0) {
            connectTimeout = overrideConnectTimeoutMs;
        }
        if (overrideReadTimeoutMs != null && overrideReadTimeoutMs > 0) {
            readTimeout = overrideReadTimeoutMs;
        }

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(connectTimeout));
        requestFactory.setReadTimeout(Duration.ofMillis(readTimeout));

        InternalServiceRequestInterceptor interceptor = new InternalServiceRequestInterceptor(
                properties.getLocalServiceName(),
                properties.getInternalServiceKey(),
                metrics
        );

        return RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .requestInterceptor(interceptor)
                .defaultStatusHandler(HttpStatusCode::isError, createErrorHandler(targetService))
                .build();
    }

    /**
     * Creates a standardized ErrorHandler mapping HTTP error statuses to typed InternalServiceException.
     */
    public static RestClient.ResponseSpec.ErrorHandler createErrorHandler(String targetService) {
        return (HttpRequest request, ClientHttpResponse response) -> {
            HttpStatusCode status = response.getStatusCode();
            String correlationId = CorrelationContext.getCorrelationId();

            String responseBody = "";
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(response.getBody(), StandardCharsets.UTF_8))) {
                responseBody = reader.lines().collect(Collectors.joining("\n"));
            } catch (Exception ignored) {
                // Ignore body extraction errors
            }

            if (responseBody.length() > 500) {
                responseBody = responseBody.substring(0, 500) + "... [truncated]";
            }

            String errorCode = status.is4xxClientError() ? "CLIENT_ERROR" : "SERVER_ERROR";
            log.warn("Internal service '{}' responded with error {} [correlationId={}]",
                    targetService, status, correlationId);

            throw new InternalServiceException(targetService, status, errorCode, correlationId, responseBody);
        };
    }
}
