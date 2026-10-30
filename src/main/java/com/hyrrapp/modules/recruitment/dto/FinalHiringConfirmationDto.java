package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinalHiringConfirmationDto {

    private Long id;
    private Long workflowId;
    private Long applicationId;
    private Long candidateId;
    private Long companyId;
    private Long offerId;
    private Integer offerVersion;
    private Long confirmedByUserId;
    private String confirmedByName;
    private LocalDateTime confirmedAt;
    private String confirmationNotes;
    private String idempotencyKey;
    private String downstreamHandoffStatus;
    private LocalDateTime createdAt;
}

