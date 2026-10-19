package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DocumentCompletenessReportDto {

    private long totalDocuments;
    private long approvedDocuments;
    private long pendingDocuments;
    private long rejectedDocuments;
    private long requiredMissingDocuments;
    private double completenessRatePercent;
}
