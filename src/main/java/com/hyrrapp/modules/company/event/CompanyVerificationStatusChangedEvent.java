package com.hyrrapp.modules.company.event;

import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.ToString;

import java.time.LocalDateTime;

@Getter
@ToString
@Builder
public class CompanyVerificationStatusChangedEvent {

    private final String eventId;
    private final Long caseId;
    private final String caseNumber;
    private final Long companyId;
    private final String companyName;
    private final VerificationCaseStatus fromStatus;
    private final VerificationCaseStatus toStatus;
    private final Long aggregateVersion;
    private final String actorEmail;
    private final String reason;
    private final LocalDateTime occurredAt;
    private final String idempotencyKey;
}
