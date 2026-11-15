package com.hyrrapp.modules.support.billing.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateBillingNoteRequest {

    @NotBlank(message = "Note text is required")
    private String noteText;

    private Boolean isConfidential;
}

