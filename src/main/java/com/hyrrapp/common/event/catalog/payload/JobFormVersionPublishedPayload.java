package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Payload contract for "job.form.version.published" (EVT-JOB-004).
 * Dynamic Job Form Engine boundary event.
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormVersionPublishedPayload {
    private Long formId;
    private Long formVersionId;
    private Integer versionNumber;
    private Long jobId;
    private Long companyId;
    private Long publishedByUserId;
    private int fieldCount;
    private Instant publishedAt;
}
