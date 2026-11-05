package com.hyrrapp.notification.delivery.adapter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Module 44: Native Java 21 HTTP Client implementation for SendGrid Mail API.
 */
@Slf4j
@Component
public class DefaultSendGridHttpClient implements SendGridHttpClient {

    @Override
    public SendGridHttpResponse sendMail(
            String endpointUrl,
            String apiKey,
            String jsonPayload,
            Map<String, String> customHeaders,
            int connectTimeoutMs,
            int readTimeoutMs
    ) throws Exception {

        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(Math.max(1000, connectTimeoutMs)))
                .build();

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(endpointUrl))
                .timeout(Duration.ofMillis(Math.max(1000, readTimeoutMs)))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + (apiKey != null ? apiKey.trim() : ""))
                .POST(HttpRequest.BodyPublishers.ofString(jsonPayload));

        if (customHeaders != null) {
            customHeaders.forEach((k, v) -> {
                if (!"authorization".equalsIgnoreCase(k) && !"content-type".equalsIgnoreCase(k)) {
                    builder.header(k, v);
                }
            });
        }

        HttpRequest request = builder.build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Map<String, String> responseHeaders = new LinkedHashMap<>();
        response.headers().map().forEach((k, list) -> {
            if (list != null && !list.isEmpty()) {
                responseHeaders.put(k, list.get(0));
            }
        });

        return SendGridHttpResponse.builder()
                .statusCode(response.statusCode())
                .headers(responseHeaders)
                .responseBody(response.body())
                .build();
    }
}

