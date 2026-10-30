package com.hyrrapp.modules.recruitment.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FinalHiringConfirmationRequest {

    private String confirmationNotes;
    private String idempotencyKey;
}

