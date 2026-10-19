package com.hyrrapp.modules.user.dto.lifecycle;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConsentPreferenceDto {
    private String consentType;
    private String displayName;
    private String description;
    private boolean mandatory;
    private boolean withdrawable;
    private String status; // GRANTED, WITHDRAWN
    private String policyVersion;
    private LocalDateTime updatedAt;
}
