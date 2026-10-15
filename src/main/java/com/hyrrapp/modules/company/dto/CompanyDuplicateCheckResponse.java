package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.company.entity.DuplicateMatchConfidence;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyDuplicateCheckResponse {

    private boolean hasConflict;
    private DuplicateMatchConfidence matchConfidence;
    private DuplicateCheckStatus duplicateCheckStatus;
    private Double matchScore;
    private String matchedField;
    private String safeWarningMessage;
    private boolean canProceed;
    private String existingCaseNumber;
    private List<String> matchReasons;
}
