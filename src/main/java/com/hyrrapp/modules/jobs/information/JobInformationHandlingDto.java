package com.hyrrapp.modules.jobs.information;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Standardized Canonical Information Handling Model for Module 19.
 * Tracks missing, undisclosed, unverified, and conflicting data across the requisition.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobInformationHandlingDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long jobId;

    // Field-level state map: e.g. "salary" -> FieldInformationStateDto
    @Builder.Default
    private Map<String, FieldInformationStateDto> fields = new HashMap<>();

    // Detected conflicts
    @Builder.Default
    private List<JobInformationConflictDto> conflicts = new ArrayList<>();

    private Boolean hasConflictingInformation;

    // Aggregate counts
    private Integer missingFieldsCount;
    private Integer undisclosedFieldsCount;
    private Integer verifiedFieldsCount;
    private Integer unverifiedFieldsCount;

    // Honest candidate notice (no leaked internal moderation notes)
    private String candidateNotice;

    // Recruiter actionable resolution items (visible to authorized managers/admin)
    @Builder.Default
    private List<String> recruiterActionItems = new ArrayList<>();

    private String policyVersion;
}

