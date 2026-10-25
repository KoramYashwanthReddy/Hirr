package com.hyrrapp.modules.user.dto.governance;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReviewDeletionRequestDto {
    @NotBlank(message = "Action is required (CANCEL or EXECUTE_NOW)")
    private String action; // CANCEL or EXECUTE_NOW
    private String reason;
}
