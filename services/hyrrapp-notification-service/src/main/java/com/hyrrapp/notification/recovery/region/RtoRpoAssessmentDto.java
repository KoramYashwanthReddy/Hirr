package com.hyrrapp.notification.recovery.region;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RtoRpoAssessmentDto {

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ComponentTarget {
        private String component;
        private String targetRto;
        private String measuredRto;
        private String targetRpo;
        private String verifiedRpo;
        private String status;
        private String notes;
    }

    private String deploymentStrategy;
    private String primaryRegion;
    private String standbyRegion;

    @Builder.Default
    private List<ComponentTarget> components = new ArrayList<>();
}

