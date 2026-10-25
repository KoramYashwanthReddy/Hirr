package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Immutable candidate submission answer snapshot stored in the Application domain.
 * Preserves the exact answers and the schema version against which they were submitted.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FormAnswerSnapshotDto {
    private Long applicationId;
    private Long jobId;
    private Long candidateUserId;
    private Long formVersionId;
    private Integer formVersionNumber;
    private Instant submittedAt;
    @Builder.Default
    private Map<String, Object> answers = new HashMap<>();
}
