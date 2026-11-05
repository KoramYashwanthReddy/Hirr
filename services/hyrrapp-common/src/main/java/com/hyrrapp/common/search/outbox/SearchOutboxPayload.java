package com.hyrrapp.common.search.outbox;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.io.Serializable;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Compact, search-relevant reference payload for outbox events.
 * Implements strict payload minimization: contains only the minimal reference metadata
 * and public/searchable attributes required for downstream index synchronization.
 * Never includes sensitive credentials, PII, raw resumes, or internal tokens.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@ToString
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SearchOutboxPayload implements Serializable {

    private String aggregateId;
    private String aggregateType;
    private Long tenantId;
    private String title;
    private String status;
    private Boolean isPublic;
    private String visibility;

    @Builder.Default
    private Map<String, Object> searchAttributes = new HashMap<>();

    public Map<String, Object> getSearchAttributes() {
        if (searchAttributes == null) {
            searchAttributes = new HashMap<>();
        }
        return searchAttributes;
    }

    public void addAttribute(String key, Object value) {
        if (key != null && !key.isBlank() && value != null) {
            validateAttributeKey(key);
            getSearchAttributes().put(key, value);
        }
    }

    private void validateAttributeKey(String key) {
        String lower = key.toLowerCase();
        if (lower.contains("password") || lower.contains("secret") || lower.contains("token")
                || lower.contains("key") || lower.contains("auth")) {
            throw new IllegalArgumentException("Prohibited sensitive key in search outbox payload: " + key);
        }
    }
}

