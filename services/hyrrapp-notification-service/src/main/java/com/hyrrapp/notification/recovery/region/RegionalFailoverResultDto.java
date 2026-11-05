package com.hyrrapp.notification.recovery.region;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegionalFailoverResultDto {

    private boolean success;
    private boolean dryRun;
    private RegionRole previousRole;
    private RegionRole newRole;
    private String activeWriterRegion;
    private long executionDurationMs;
    private String message;
    private Instant completedAt;

    @Builder.Default
    private List<String> stepLogs = new ArrayList<>();
}

