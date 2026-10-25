package com.hyrrapp.modules.user.dto.governance;

import com.hyrrapp.modules.user.entity.CorrectionRequestStatus;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewCorrectionRequestDto {
    @NotNull(message = "Review status is required (APPROVED or REJECTED)")
    private CorrectionRequestStatus status;
    private String reviewNotes;
}
