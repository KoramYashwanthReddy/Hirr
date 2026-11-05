package com.hyrrapp.search.eligibility;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Educational qualification record for candidate eligibility assessment (Module 67).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateEducationInputDto {
    private String degree;
    private String fieldOfStudy;
    private String institution;
    private Integer startYear;
    private Integer graduationYear;
    @Builder.Default
    private Boolean completed = true;
    @Builder.Default
    private QualificationLevel level = QualificationLevel.NONE;
    @Builder.Default
    private Boolean verified = false;
}

