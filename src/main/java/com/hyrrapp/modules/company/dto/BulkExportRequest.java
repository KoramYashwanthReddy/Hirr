package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationCaseStatus;
import lombok.*;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkExportRequest {
    private List<Long> caseIds;
    private VerificationCaseStatus statusFilter;
    @Builder.Default
    private String format = "CSV";
}
