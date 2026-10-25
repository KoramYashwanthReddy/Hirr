package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Top-level Job Form definition metadata DTO.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormDto {
    private Long id;
    private Long jobId;
    private Long companyId;
    private String title;
    private String description;
    private Long currentPublishedVersionId;
    private Integer currentVersionNumber;
    private Instant createdAt;
    private Instant updatedAt;
}
