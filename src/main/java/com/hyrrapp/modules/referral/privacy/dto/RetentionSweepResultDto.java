package com.hyrrapp.modules.referral.privacy.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RetentionSweepResultDto {

    private boolean dryRun;
    private int policiesEvaluated;
    private int eligibleSubmissionsCount;
    private int eligibleEvidenceDocumentsCount;
    private int eligibleNotificationLogsCount;
    private int totalRecordsAnonymized;
    private int totalFilesPurged;
    private int totalRecordsHeld;
    private String statusMessage;
    private Map<String, Integer> categoryBreakdown;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime executedAt;
}

