package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorrectionRequirementsResponse {

    private Long caseId;
    private String stageKey;
    private String stageName;
    private String status;
    private String category;
    private String reason;
    @Builder.Default
    private List<String> requestedFields = new ArrayList<>();
    private String directives;
    private LocalDateTime requestedAt;
    private String requestedBy;
}
