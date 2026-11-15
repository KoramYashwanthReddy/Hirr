package com.hyrrapp.modules.jobs.responsiveness.classification;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Module 38: Structured representation of a verified recruiter response event.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualifyingResponseEvent implements Serializable {

    private static final long serialVersionUID = 1L;

    private String eventId;
    private Long applicationId;
    private MeaningfulResponseEventType eventType;
    private LocalDateTime eventTimestamp;
    private String actorRole;
    private Long actorUserId;
    private Boolean isCandidateFacing;
    private String sourceReference;
    private String eventSummary;
}

