package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RejectCampaignRequest {

    @NotBlank(message = "Rejection reason code is mandatory")
    private String rejectionReasonCode;

    @NotBlank(message = "Rejection notes are mandatory to explain required changes")
    private String rejectionNotes;
}

