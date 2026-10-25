package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload contract for "application.submitted" (EVT-APP-001).
 * Preserves candidateUserId and pinned formVersionId without raw PII form dumps.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationSubmittedPayload {
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long candidateUserId;
    private Long formVersionId;
    private Instant submittedAt;
    private String candidateEmail;
}
