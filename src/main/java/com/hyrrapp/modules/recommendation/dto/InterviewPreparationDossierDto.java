package com.hyrrapp.modules.recommendation.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Complete interview preparation dossier providing interviewers and hiring managers
 * with unified briefing context: candidate profile, job requirements, question prompts,
 * evaluation rubric, and preparation checklist status.
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewPreparationDossierDto {

    private Long interviewId;
    private Long applicationId;
    private Long candidateId;
    private Long jobId;

    // Interview logistics
    private String roundType;
    private String interviewType;
    private String status;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String meetingLink;
    private String meetingInstructions;
    private String location;
    private String interviewerName;

    // Candidate profile briefing
    private String candidateName;
    private String candidateHeadline;
    private String candidateBio;
    private Double yearsOfExperience;
    @Builder.Default
    private List<String> candidateSkills = new ArrayList<>();
    @Builder.Default
    private List<CandidateExperienceBrief> pastExperience = new ArrayList<>();

    // Job requisition context
    private String jobTitle;
    private String companyName;
    private String jobDescription;
    @Builder.Default
    private List<String> requiredSkills = new ArrayList<>();
    @Builder.Default
    private List<String> keyFocusAreas = new ArrayList<>();

    // Preparation checklist status
    private boolean checklistCompleted;
    private boolean reviewedCandidateProfile;
    private boolean reviewedJobRequirements;
    private boolean reviewedQuestions;
    private boolean reviewedRubric;
    private String checklistNotes;

    // Question bank & rubric
    @Builder.Default
    private List<InterviewQuestionPrompt> questionPrompts = new ArrayList<>();
    @Builder.Default
    private List<RubricDimension> rubricDimensions = new ArrayList<>();
    private String evaluationGuidance;
    private boolean evaluationSubmitted;

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CandidateExperienceBrief {
        private String title;
        private String company;
        private String duration;
        private String description;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class InterviewQuestionPrompt {
        private String category;
        private String question;
        private String competency;
        private String whatToLookFor;
        private String difficulty; // BASIC, INTERMEDIATE, ADVANCED
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class RubricDimension {
        private String name;
        private String description;
        private Integer maxScore;
        private String criteria1;
        private String criteria3;
        private String criteria5;
    }
}
