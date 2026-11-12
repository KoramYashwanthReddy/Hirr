package com.hyrrapp.modules.jobs.trust;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Audit trail and provenance record supporting trust claims for a job.
 * Discloses only safe, non-sensitive audit metadata.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrustProvenanceRecord implements Serializable {

    private static final long serialVersionUID = 1L;

    private String signalName;
    private String authoritativeSource;
    private Long sourceEntityId;
    private String sourceEntityType;
    private LocalDateTime evidenceTimestamp;
    private String verificationRule;
    private Boolean isCurrentValid;
    private String notes;
}

