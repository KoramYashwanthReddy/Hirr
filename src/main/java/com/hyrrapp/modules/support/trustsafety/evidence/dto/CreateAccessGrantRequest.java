package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateAccessGrantRequest {

    private Long evidenceId; // Optional: if null, applies to investigation scope for authorized operations

    @NotNull(message = "Target user ID is required")
    private Long grantedToUserId;

    @NotBlank(message = "Target user email is required")
    private String grantedToEmail;

    @Builder.Default
    private String permittedOperations = "VIEW_METADATA"; // VIEW_METADATA, RETRIEVE_CONTENT, VERIFY_INTEGRITY, ALL_PERMITTED

    @NotBlank(message = "Access justification is required")
    private String justification;

    @Builder.Default
    private Integer durationHours = 72; // Default 3 days
}

