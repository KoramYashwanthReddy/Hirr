package com.hyrrapp.modules.referral.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ExtractedResumeProfileDto {

    private Long submissionId;
    private Long candidateUserId;
    private Long companyId;
    private Long documentId;
    private Integer resumeVersion;
    private String fullName;
    private String email;
    private String phone;
    private String location;
    private String summary;
    private Double qualityScore;

    @Builder.Default
    private List<Map<String, Object>> workExperiences = new ArrayList<>();

    @Builder.Default
    private List<Map<String, Object>> qualifications = new ArrayList<>();

    @Builder.Default
    private List<NormalizedSkillDto> skills = new ArrayList<>();

    @Builder.Default
    private List<String> qualityIssues = new ArrayList<>();

    private LocalDateTime processedAt;
}

