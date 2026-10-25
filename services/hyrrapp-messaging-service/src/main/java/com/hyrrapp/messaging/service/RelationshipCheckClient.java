package com.hyrrapp.messaging.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

@Slf4j
@Component
public class RelationshipCheckClient {

    private final RestTemplate restTemplate;
    private final String socialServiceUrl;
    private final String internalServiceKey;

    public RelationshipCheckClient(
            @Value("${hyrrapp.services.endpoints.social.baseUrl:http://localhost:8090}") String socialServiceUrl,
            @Value("${hyrrapp.services.internal-service-key}") String internalServiceKey
    ) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(2000);
        factory.setReadTimeout(3000);
        this.restTemplate = new RestTemplate(factory);
        this.socialServiceUrl = socialServiceUrl;
        this.internalServiceKey = internalServiceKey;
    }

    public boolean isBlocked(Long user1Id, Long user2Id) {
        if (user1Id == null || user2Id == null || user1Id.equals(user2Id)) {
            return false;
        }

        try {
            String url = socialServiceUrl + "/internal/v1/social/is-blocked?party1Type=USER&party1Id=" + user1Id +
                         "&party2Type=USER&party2Id=" + user2Id;

            HttpHeaders headers = new HttpHeaders();
            headers.set("X-Internal-Service-Key", internalServiceKey);
            headers.set("X-Caller-Service", "messaging");
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));

            HttpEntity<Void> entity = new HttpEntity<>(headers);
            ResponseEntity<Map> response = restTemplate.exchange(url, HttpMethod.GET, entity, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object data = response.getBody().get("data");
                if (data instanceof Boolean b) {
                    return b;
                }
            }
        } catch (Exception ex) {
            log.warn("Could not query Social Service for block status between {} and {}: {}", user1Id, user2Id, ex.getMessage());
        }

        return false;
    }
}
