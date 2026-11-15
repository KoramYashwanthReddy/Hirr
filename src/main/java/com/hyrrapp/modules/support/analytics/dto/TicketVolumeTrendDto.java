package com.hyrrapp.modules.support.analytics.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketVolumeTrendDto {
    private String interval; // DAILY, HOURLY, WEEKLY, MONTHLY
    private List<VolumeDataPointDto> datapoints;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class VolumeDataPointDto {
        private String bucketLabel; // e.g. "2026-11-14" or "2026-11-14 10:00"
        private String timestamp;    // ISO timestamp
        private long createdCount;
        private long resolvedCount;
        private long netChange;
    }
}

