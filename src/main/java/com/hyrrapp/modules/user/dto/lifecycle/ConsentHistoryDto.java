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
public class ConsentHistoryDto {
    private Long id;
    private String consentType;
    private String action;
    private String policyVersion;
    private String source;
    private LocalDateTime createdAt;
}
