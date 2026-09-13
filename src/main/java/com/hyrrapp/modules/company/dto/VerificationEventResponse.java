package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VerificationEventResponse {
    private Long id;
    private Long companyId;
    private VerificationStatus fromStatus;
    private VerificationStatus toStatus;
    private String actorEmail;
    private String notes;
    private LocalDateTime createdAt;
}
