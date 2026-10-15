package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationBulkItemStatus;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BulkItemResultDto {
    private Long caseId;
    private String caseNumber;
    private String companyName;
    private VerificationBulkItemStatus status;
    private String message;
    private boolean retryEligible;
}
