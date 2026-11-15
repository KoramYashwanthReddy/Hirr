package com.hyrrapp.modules.application.transparency.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationDeadlineDto {

    private String deadlineId;

    /**
     * RECRUITER_RESPONSE_SLA, INTERVIEW_SCHEDULED, OFFER_EXPIRATION, APPLICATION_DEADLINE, CANDIDATE_ACTION
     */
    private String deadlineType;

    private String deadlineTypeDisplayName;
    private LocalDateTime deadlineDate;

    @Builder.Default
    private String timezone = "UTC";

    /**
     * UPCOMING, APPROACHING, DUE, PASSED, COMPLETED, CANCELLED, EXTENDED, UNAVAILABLE
     */
    private String status;

    private boolean isConfirmed;

    /**
     * CONFIRMED_FACT, EMPLOYER_SLA, HISTORICAL_AGGREGATE, NOT_AVAILABLE
     */
    private String provenance;

    private String sourceDescription;
    private Long remainingHours;
    private Long remainingDays;
    private String associatedActionUrl;
    private String associatedActionLabel;
}

