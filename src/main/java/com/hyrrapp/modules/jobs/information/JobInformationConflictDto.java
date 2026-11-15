package com.hyrrapp.modules.jobs.information;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Standardized representation of an identified conflict between job fields.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobInformationConflictDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private String conflictCode;
    @Builder.Default
    private List<String> affectedFields = new ArrayList<>();
    private String severity; // HIGH, MEDIUM, LOW
    private String description;
    private Boolean isConfirmed;
    private Boolean isResolved;
    private String resolutionReason;
}

