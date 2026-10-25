package com.hyrrapp.common.contract.event.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload for "job.form.version.published" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormVersionPublishedEventPayload {
    private Long formId;
    private Long formVersionId;
    private Integer versionNumber;
    private Long jobId;
    private Long companyId;
    private Long publishedByUserId;
    private int fieldCount;
    private Instant publishedAt;
}
