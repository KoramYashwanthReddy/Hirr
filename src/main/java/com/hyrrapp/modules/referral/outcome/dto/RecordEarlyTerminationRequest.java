package com.hyrrapp.modules.referral.outcome.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecordEarlyTerminationRequest {

    @NotNull(message = "joiningConfirmationId is required")
    private Long joiningConfirmationId;

    @NotNull(message = "terminationDate is required")
    private LocalDate terminationDate;

    @Size(max = 64)
    private String terminationReasonCategory;

    @Size(max = 2000)
    private String terminationDetails;

    @Size(max = 255)
    private String evidenceReference;

    @Size(max = 128)
    private String idempotencyKey;
}

