package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarSecuritySettingsDto {

    private Long companyId;

    private String companyName;

    @NotNull(message = "Data retention days is required")
    @Min(value = 30, message = "Data retention period must be at least 30 days")
    @Max(value = 3650, message = "Data retention period cannot exceed 3650 days (10 years)")
    private Integer dataRetentionDays;

    @NotNull(message = "Anonymize candidate after days is required")
    @Min(value = 30, message = "Candidate anonymization period must be at least 30 days")
    @Max(value = 3650, message = "Candidate anonymization period cannot exceed 3650 days")
    private Integer anonymizeCandidateAfterDays;

    private Boolean enforcePrivateMasking;

    private Boolean restrictExternalSyncProviders;

    private String allowedMeetingProviders;

    private Boolean requireWebhookSignatureVerification;

    @NotNull(message = "Audit log retention days is required")
    @Min(value = 90, message = "Audit log retention period must be at least 90 days for compliance")
    @Max(value = 3650, message = "Audit log retention period cannot exceed 3650 days")
    private Integer auditLogRetentionDays;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updatedAt;

    private String updatedBy;
}
