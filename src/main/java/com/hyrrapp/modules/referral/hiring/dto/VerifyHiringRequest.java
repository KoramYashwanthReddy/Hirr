package com.hyrrapp.modules.referral.hiring.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerifyHiringRequest {

    private Long offerId;

    @Size(max = 64)
    private String evidenceType;

    @Size(max = 512)
    private String evidenceReference;

    @Size(max = 2000)
    private String verificationNotes;

    @Size(max = 128)
    private String idempotencyKey;
}

