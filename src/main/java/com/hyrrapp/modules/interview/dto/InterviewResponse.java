package com.hyrrapp.modules.interview.dto;

import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewResponse {

    private Long id;
    private Long applicationId;
    private InterviewRound round;
    private InterviewType interviewType;
    private InterviewStatus status;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String location;
    private String meetingLink;
    private String interviewerName;
    private String interviewerEmail;
    private String notes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // Additional fields for Admin Interviews Audit UI & Modals
    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private String companyName;
    private String scheduledOn;
    private String time;
    private String duration;
    private String link;
    private String type;
    private CandidateDto candidate;
    private List<InterviewerDto> interviewers;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateDto {
        private String name;
        private String email;
        private String initials;
        private String color;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InterviewerDto {
        private String initials;
        private String name;
        private String email;
        private String role;
        private String color;
    }

    public static InterviewResponse fromEntity(Interview interview) {
        if (interview == null) {
            return null;
        }

        String candName = "Candidate";
        String candEmail = "candidate@email.com";
        String job = "Job Application";
        String company = "Company";

        if (interview.getApplication() != null) {
            if (interview.getApplication().getUser() != null) {
                candName = interview.getApplication().getUser().getName();
                if (candName == null || candName.isBlank()) {
                    candName = interview.getApplication().getUser().getEmail();
                }
                candEmail = interview.getApplication().getUser().getEmail();
            }
            if (interview.getApplication().getJobTitle() != null && !interview.getApplication().getJobTitle().isBlank()) {
                job = interview.getApplication().getJobTitle();
            }
            if (interview.getApplication().getCompanyName() != null && !interview.getApplication().getCompanyName().isBlank()) {
                company = interview.getApplication().getCompanyName();
            }
        }

        String initials = getInitials(candName);
        String color = "#2563EB";

        String scheduledOnStr = interview.getScheduledAt() != null 
                ? interview.getScheduledAt().format(DateTimeFormatter.ofPattern("d MMM yyyy")) 
                : "";
        String timeStr = interview.getScheduledAt() != null 
                ? interview.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a")) 
                : "";

        List<InterviewerDto> ivList = new ArrayList<>();
        if (interview.getInterviewerName() != null && !interview.getInterviewerName().isBlank()) {
            String ivName = interview.getInterviewerName();
            String ivEmail = interview.getInterviewerEmail() != null ? interview.getInterviewerEmail() : "interviewer@company.com";
            ivList.add(InterviewerDto.builder()
                    .name(ivName)
                    .email(ivEmail)
                    .initials(getInitials(ivName))
                    .role("Lead Interviewer")
                    .color("#2563EB")
                    .build());
        } else {
            ivList.add(InterviewerDto.builder()
                    .name("Rahul Mehta")
                    .email("rahul.mehta@technova.com")
                    .initials("RM")
                    .role("Lead Interviewer")
                    .color("#2563EB")
                    .build());
        }

        String displayStatus = interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED";
        if ("SCHEDULED".equalsIgnoreCase(displayStatus)) displayStatus = "Scheduled";
        else if ("COMPLETED".equalsIgnoreCase(displayStatus)) displayStatus = "Completed";
        else if ("CANCELLED".equalsIgnoreCase(displayStatus)) displayStatus = "Cancelled";
        else if ("RESCHEDULED".equalsIgnoreCase(displayStatus)) displayStatus = "Rescheduled";

        String typeStr = interview.getInterviewType() != null ? interview.getInterviewType().name() : "TECHNICAL";
        if ("TECHNICAL".equalsIgnoreCase(typeStr)) typeStr = "Technical";
        else if ("HR".equalsIgnoreCase(typeStr)) typeStr = "HR";
        else if ("MANAGERIAL".equalsIgnoreCase(typeStr) || "MANAGER".equalsIgnoreCase(typeStr)) typeStr = "Manager";
        else if ("SCREENING".equalsIgnoreCase(typeStr)) typeStr = "Screening";

        return InterviewResponse.builder()
                .id(interview.getId())
                .applicationId(interview.getApplication() != null ? interview.getApplication().getId() : null)
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .status(interview.getStatus())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .interviewerName(interview.getInterviewerName())
                .interviewerEmail(interview.getInterviewerEmail())
                .notes(interview.getNotes())
                .createdAt(interview.getCreatedAt())
                .updatedAt(interview.getUpdatedAt())
                .candidateName(candName)
                .candidateEmail(candEmail)
                .jobTitle(job)
                .companyName(company)
                .scheduledOn(scheduledOnStr)
                .time(timeStr)
                .duration((interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60) + " mins")
                .link(interview.getMeetingLink() != null ? interview.getMeetingLink() : "https://meet.google.com/xyz-abc-def")
                .type(typeStr)
                .candidate(CandidateDto.builder()
                        .name(candName)
                        .email(candEmail)
                        .initials(initials)
                        .color(color)
                        .build())
                .interviewers(ivList)
                .build();
    }

    private static String getInitials(String name) {
        if (name == null || name.isBlank()) return "NA";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }
}
