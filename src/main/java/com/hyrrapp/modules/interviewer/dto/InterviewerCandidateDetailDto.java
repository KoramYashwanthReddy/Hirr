package com.hyrrapp.modules.interviewer.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewerCandidateDetailDto {
    private Long id;
    private String name;
    private String email;
    private String phone;
    private String appliedPosition;
    private String status;
    private Long applicationId;
    private Long interviewId;

    private CandidateOverviewDto overview;
    private CandidateResumeBriefDto resume;
    private CandidateApplicationBriefDto application;
    private List<CandidateInterviewHistoryDto> interviewHistory;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateOverviewDto {
        private String experience;
        private String location;
        private String currentRole;
        private String currentCompany;
        private String appliedPosition;
        private String interviewRound;
        private String interviewDate;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateResumeBriefDto {
        private String summary;
        private List<CandidateWorkExperienceDto> experience;
        private List<CandidateEducationBriefDto> education;
        private List<String> skills;
        private List<CandidateProjectBriefDto> projects;
        private List<String> certifications;
        private Long resumeDocumentId;
        private String resumeDownloadUrl;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateWorkExperienceDto {
        private String role;
        private String company;
        private String period;
        private String desc;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateEducationBriefDto {
        private String degree;
        private String institution;
        private String year;
        private String grade;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateProjectBriefDto {
        private String title;
        private String desc;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateApplicationBriefDto {
        private String jobTitle;
        private String appliedDate;
        private String status;
        private String currentStage;
        private String recruiter;
        private String hiringManager;
        private List<TimelineStageDto> timeline;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class TimelineStageDto {
        private String stage;
        private String date;
        private boolean done;
        private boolean current;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class CandidateInterviewHistoryDto {
        private String round;
        private String interviewer;
        private String date;
        private String score;
        private String recommendation;
        private String status;
    }
}
