package com.hyrrapp.modules.referral.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExtendTokenExpirationRequest {

    @NotNull(message = "New expiration timestamp is required")
    private LocalDateTime newExpiresAt;

    @Size(max = 255, message = "Extension reason cannot exceed 255 characters")
    private String extensionReason;
}

