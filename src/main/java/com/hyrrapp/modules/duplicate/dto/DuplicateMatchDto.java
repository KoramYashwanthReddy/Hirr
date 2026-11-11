package com.hyrrapp.modules.duplicate.dto;

import com.hyrrapp.modules.duplicate.model.DuplicateConfidence;
import com.hyrrapp.modules.duplicate.model.DuplicateMatchCategory;
import com.hyrrapp.modules.duplicate.model.DuplicateSubjectType;
import com.hyrrapp.modules.resumeintelligence.duplicate.enums.DuplicateReviewStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DuplicateMatchDto {

    private Long id;
    private Long caseId;
    private Long companyId;
    private DuplicateSubjectType sourceRecordType;
    private Long sourceRecordId;
    private DuplicateSubjectType matchedRecordType;
    private Long matchedRecordId;
    private DuplicateMatchCategory matchCategory;
    private DuplicateConfidence confidenceLevel;
    private Double confidenceScore;
    private String evidenceSummary;
    private List<String> matchedSignals;
    private DuplicateReviewStatus matchStatus;
    private LocalDateTime createdAt;
    private List<DuplicateFindingDto> findings;
}

