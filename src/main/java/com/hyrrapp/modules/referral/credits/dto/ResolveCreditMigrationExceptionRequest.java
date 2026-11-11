package com.hyrrapp.modules.referral.credits.dto;

import com.hyrrapp.modules.referral.credits.enums.MigrationExceptionResolutionStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResolveCreditMigrationExceptionRequest {

    @NotNull(message = "Resolution status is required")
    private MigrationExceptionResolutionStatus resolutionStatus;

    @NotBlank(message = "Resolution notes are required")
    private String resolutionNotes;
}

