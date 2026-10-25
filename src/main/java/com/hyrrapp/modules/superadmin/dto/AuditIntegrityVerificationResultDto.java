package com.hyrrapp.modules.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditIntegrityVerificationResultDto {
    private int totalEventsChecked;
    private boolean intact;
    private int tamperedCount;
    private List<String> tamperedEventRefs;
    private LocalDateTime verifiedAt;
    private String statusMessage;
}
