package com.hyrrapp.common.contract.event.payload;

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
 * Payload for "job.published" Kafka domain event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobPublishedEventPayload {
    private Long jobId;
    private Long companyId;
    private String title;
    private String department;
    private String employmentType;
    private String location;
    private String salaryRange;
    @Builder.Default
    private List<String> skills = new ArrayList<>();
    private Long formVersionId;
    private Instant publishedAt;
}
