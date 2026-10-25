package com.hyrrapp.common.contract.event.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload for "application.submitted" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApplicationSubmittedEventPayload {
    private Long applicationId;
    private Long jobId;
    private Long companyId;
    private Long candidateUserId;
    private Long formVersionId;
    private String candidateEmail;
    private String candidateName;
    private String resumeUrl;
    private Instant submittedAt;
}
