package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ApplicationFullDetailsResponse {

    private Long id;
    private String applicationCode;
    private CandidateProfile candidate;
    private JobInfo job;
    private CompanyInfo company;
    private RecruiterInfo recruiter;
    private List<StageStep> stepper;
    private ApplicationOverview overview;
    private CandidateSummary summary;
    private List<NoteItem> notes;
    private List<TimelineItem> timeline;
    private List<InterviewItem> interviews;
    private List<FeedbackItem> feedbacks;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CandidateProfile {
        private String name;
        private String initials;
        private String email;
        private String phone;
        private String location;
        private String status;
        private String linkedinUrl;
        private String resumeUrl;
        private String avatarBg;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class JobInfo {
        private String title;
        private String employmentType;
        private String department;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CompanyInfo {
        private String name;
        private String logoUrl;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class RecruiterInfo {
        private String name;
        private String email;
        private String avatarBg;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class StageStep {
        private int stepNumber;
        private String stageName;
        private String status; // DONE, IN_PROGRESS, PENDING
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class ApplicationOverview {
        private String jobTitle;
        private String jobType;
        private String department;
        private String location;
        private String appliedOn;
        private String currentStage;
        private String applicationStatus;
        private String expectedSalary;
        private String noticePeriod;
        private String availability;
        private List<String> skills;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class CandidateSummary {
        private String description;
        private String experienceYears;
        private int projectsCount;
        private String education;
        private String profileScore;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class NoteItem {
        private String author;
        private String timestamp;
        private String content;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class TimelineItem {
        private String type;
        private String title;
        private String description;
        private String timestamp;
        private String color;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class InterviewItem {
        private Long id;
        private String round;
        private String date;
        private String time;
        private String status;
        private List<String> evaluators;
        private String meetingLink;
    }

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class FeedbackItem {
        private String evaluator;
        private String rating;
        private String comments;
        private String date;
    }
}
