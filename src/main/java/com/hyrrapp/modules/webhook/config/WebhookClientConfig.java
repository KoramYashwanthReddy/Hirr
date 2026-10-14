package com.hyrrapp.modules.webhook.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.concurrent.Executors;

@Configuration
public class WebhookClientConfig {

    @Bean(name = "webhookHttpClient")
    public HttpClient webhookHttpClient(
            @Value("${hyrrapp.webhooks.delivery.connect-timeout-seconds:5}") long connectTimeoutSeconds,
            @org.springframework.beans.factory.annotation.Autowired(required = false)
            com.hyrrapp.modules.integration.resilience.OutboundNetworkSecurityService outboundSecurityService
    ) {
        HttpClient.Builder builder = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(connectTimeoutSeconds))
                .followRedirects(HttpClient.Redirect.NEVER)
                .executor(Executors.newFixedThreadPool(16, r -> {
                    Thread t = new Thread(r, "webhook-http-worker");
                    t.setDaemon(true);
                    return t;
                }));
        if (outboundSecurityService != null) {
            outboundSecurityService.configureHttpClientBuilder(builder);
        }
        return builder.build();
    }
}
