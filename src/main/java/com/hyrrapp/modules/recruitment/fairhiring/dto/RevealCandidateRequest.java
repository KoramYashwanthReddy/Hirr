package com.hyrrapp.modules.recruitment.fairhiring.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevealCandidateRequest {

    @NotBlank(message = "An auditable justification reason is required to reveal candidate information")
    private String reason;

    @Builder.Default
    private String revealedFields = "ALL";
}
