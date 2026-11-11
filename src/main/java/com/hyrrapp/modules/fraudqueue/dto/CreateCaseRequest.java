package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.CasePriority;
import com.hyrrapp.modules.fraudqueue.model.SubjectType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCaseRequest {

    @NotNull(message = "Company ID is required")
    private Long companyId;

    @NotNull(message = "Subject type is required")
    private SubjectType subjectType;

    @NotBlank(message = "Subject ID is required")
    private String subjectId;

    private Long referralId;
    private Long campaignId;

    @Builder.Default
    private CasePriority priority = CasePriority.MEDIUM;

    private String investigationObjective;
    private Integer riskScore;
    private String riskCategory;
    private String primarySignalType;

    private List<CreateAlertRequest> initialAlerts;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateAlertRequest {
        private String sourceModule;
        private String alertType;
        private String severity;
        private String title;
        private String description;
        private String evidencePayloadJson;
        private String signalSourceRef;
    }
}

