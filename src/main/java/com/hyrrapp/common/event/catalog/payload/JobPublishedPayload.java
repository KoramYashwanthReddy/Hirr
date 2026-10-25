package com.hyrrapp.common.event.catalog.payload;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Payload contract for "job.published" (EVT-JOB-002).
 */
@Data
@Builder(toBuilder = true)
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobPublishedPayload {
    private Long jobId;
    private Long companyId;
    private String title;
    private String employmentType;
    private String location;
    private String salaryRange;
    @Builder.Default
    private List<String> skills = new ArrayList<>();
    private Long formVersionId;
    private Long recruiterId;
    private Instant publishedAt;
}
