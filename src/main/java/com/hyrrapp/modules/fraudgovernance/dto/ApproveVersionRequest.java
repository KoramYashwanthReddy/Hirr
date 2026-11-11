package com.hyrrapp.modules.fraudgovernance.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApproveVersionRequest {

    @Builder.Default
    private String decision = "APPROVED";

    private String decisionNotes;
}

