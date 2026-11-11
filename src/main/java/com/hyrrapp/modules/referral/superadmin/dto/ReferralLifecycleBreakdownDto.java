package com.hyrrapp.modules.referral.superadmin.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReferralLifecycleBreakdownDto {

    private long totalReferrals;
    private List<StatusCountDto> statusBreakdown;
    private List<LifecycleCountDto> lifecycleBreakdown;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusCountDto {
        private String status;
        private String displayName;
        private long count;
        private double percentage;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LifecycleCountDto {
        private String lifecycleState;
        private String displayName;
        private long count;
        private double percentage;
        private boolean terminal;
    }
}

