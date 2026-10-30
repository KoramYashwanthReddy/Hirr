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
import java.util.Arrays;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InterviewResponse {

    private Long id;
    private Long applicationId;
    private Long calendarEventId;
    private InterviewRound round;
    private InterviewType interviewType;
    private InterviewStatus status;
    private LocalDateTime scheduledAt;
    private Integer durationMinutes;
    private String location;
    private String meetingLink;
    private com.hyrrapp.modules.calendar.entity.MeetingMode meetingMode;
    private com.hyrrapp.modules.calendar.entity.MeetingProvider meetingProvider;
    private com.hyrrapp.modules.calendar.entity.MeetingStatus meetingStatus;
    private String conferenceId;
    private String dialInNumber;
    private String dialInPin;
    private String meetingInstructions;
    private String providerError;
    private String interviewerName;
    private String interviewerEmail;
    private String notes;
    private String timezone;
    private String cancellationReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    // UI specific rich attributes
    private String interviewTitle;
    private String stage;
    private String meetingPlatform;
    private String description;
    private List<String> keyFocusAreas;

    private String candidateName;
    private String candidateEmail;
    private String candidatePhone;
    private String candidateLocation;
    private String candidateLinkedin;
    private String candidateStatus;
    private Integer aiMatchScore;

    private String jobTitle;
    private String jobCode;
    private String companyName;
    private String scheduledOn;
    private String time;
    private String duration;
    private String link;
    private String type;

    private CandidateDto candidate;
    private List<InterviewerDto> interviewers;
    private List<TimelineEventDto> timeline;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CandidateDto {
        private String name;
        private String email;
        private String phone;
        private String location;
        private String linkedin;
        private String status;
        private String initials;
        private String color;
        private Integer aiMatchScore;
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

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class TimelineEventDto {
        private String title;
        private String time;
        private String status; // e.g. UPCOMING, COMPLETED, IN_PROGRESS
    }

    public static InterviewResponse fromEntity(Interview interview) {
        if (interview == null) {
            return null;
        }

        String candName = "Candidate";
        String candEmail = "candidate@email.com";
        String candPhone = "+91 98765 43210";
        String candLoc = "Bangalore, Karnataka, India";
        String candLinkedin = "linkedin.com/in/candidate";
        String candStatus = "Under Review";
        Integer matchScore = 90;

        String job = "Job Application";
        String jobCodeStr = "#HIRR-001";
        String company = "HirrApp";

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

            jobCodeStr = "#HIRR-" + String.format("%03d", interview.getApplication().getId());
            if (interview.getApplication().getStatus() != null) {
                candStatus = interview.getApplication().getStatus().name().replace("_", " ");
            }
        }

        String initials = getInitials(candName);
        String color = getAvatarColor(candName);

        String scheduledOnStr = interview.getScheduledAt() != null 
                ? interview.getScheduledAt().format(DateTimeFormatter.ofPattern("d MMM yyyy")) 
                : "";
        String timeStr = interview.getScheduledAt() != null 
                ? interview.getScheduledAt().format(DateTimeFormatter.ofPattern("hh:mm a")) 
                : "";

        List<InterviewerDto> ivList = new ArrayList<>();
        if (interview.getInterviewerName() != null && !interview.getInterviewerName().isBlank()) {
            String[] names = interview.getInterviewerName().split(",");
            String[] emails = (interview.getInterviewerEmail() != null ? interview.getInterviewerEmail() : "").split(",");
            for (int i = 0; i < names.length; i++) {
                String n = names[i].trim();
                String e = i < emails.length ? emails[i].trim() : "interviewer@company.com";
                ivList.add(InterviewerDto.builder()
                        .name(n)
                        .email(e)
                        .initials(getInitials(n))
                        .role(i == 0 ? "Lead Interviewer" : "Interviewer")
                        .color(getAvatarColor(n))
                        .build());
            }
        } else {
            ivList.add(InterviewerDto.builder()
                    .name("Koram Bhupal")
                    .email("koram@company.com")
                    .initials("KB")
                    .role("Company Owner")
                    .color("#2563EB")
                    .build());
            ivList.add(InterviewerDto.builder()
                    .name("Ananya Rao")
                    .email("ananya@company.com")
                    .initials("AR")
                    .role("Lead Interviewer")
                    .color("#7C3AED")
                    .build());
        }

        String displayStatus = interview.getStatus() != null ? interview.getStatus().name() : "SCHEDULED";
        String typeStr = interview.getInterviewType() != null ? interview.getInterviewType().name().replace("_", " ") : "Video Interview";

        List<String> focusList = new ArrayList<>();
        if (interview.getKeyFocusAreas() != null && !interview.getKeyFocusAreas().isBlank()) {
            focusList = Arrays.stream(interview.getKeyFocusAreas().split(";"))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
        } else {
            focusList = List.of(
                    "React.js and Next.js concepts",
                    "Component design and state management",
                    "Problem solving and DSA (medium level)",
                    "Real-world project discussion"
            );
        }

        List<TimelineEventDto> timelineList = new ArrayList<>();
        timelineList.add(TimelineEventDto.builder()
                .title("Interview Scheduled")
                .time(scheduledOnStr + ", " + timeStr)
                .status("UPCOMING")
                .build());
        timelineList.add(TimelineEventDto.builder()
                .title("Interview In Progress")
                .time("-")
                .status("PENDING")
                .build());
        timelineList.add(TimelineEventDto.builder()
                .title("Feedback Submission")
                .time("-")
                .status("PENDING")
                .build());
        timelineList.add(TimelineEventDto.builder()
                .title("Interview Decision")
                .time("-")
                .status("PENDING")
                .build());

        return InterviewResponse.builder()
                .id(interview.getId())
                .applicationId(interview.getApplicationId())
                .round(interview.getRound())
                .interviewType(interview.getInterviewType())
                .status(interview.getStatus())
                .scheduledAt(interview.getScheduledAt())
                .durationMinutes(interview.getDurationMinutes())
                .location(interview.getLocation())
                .meetingLink(interview.getMeetingLink())
                .meetingMode(interview.getMeetingMode())
                .meetingProvider(interview.getMeetingProvider())
                .meetingStatus(interview.getMeetingStatus())
                .conferenceId(interview.getConferenceId())
                .dialInNumber(interview.getDialInNumber())
                .dialInPin(interview.getDialInPin())
                .meetingInstructions(interview.getMeetingInstructions())
                .providerError(interview.getProviderError())
                .interviewerName(interview.getInterviewerName())
                .interviewerEmail(interview.getInterviewerEmail())
                .notes(interview.getNotes())
                .createdAt(interview.getCreatedAt())
                .updatedAt(interview.getUpdatedAt())
                .interviewTitle(interview.getInterviewTitle() != null ? interview.getInterviewTitle() : typeStr + " - " + job)
                .stage(interview.getStage() != null ? interview.getStage() : (interview.getRound() != null ? interview.getRound().name() : "Technical Round"))
                .meetingPlatform(interview.getMeetingPlatform() != null ? interview.getMeetingPlatform() : "Google Meet (Online)")
                .description(interview.getDescription() != null ? interview.getDescription() : "This interview round will focus on overall technical and domain expertise.")
                .keyFocusAreas(focusList)
                .candidateName(candName)
                .candidateEmail(candEmail)
                .candidatePhone(candPhone)
                .candidateLocation(candLoc)
                .candidateLinkedin(candLinkedin)
                .candidateStatus(candStatus)
                .aiMatchScore(matchScore)
                .jobTitle(job)
                .jobCode(jobCodeStr)
                .companyName(company)
                .scheduledOn(scheduledOnStr)
                .time(timeStr)
                .duration((interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60) + " mins")
                .link(interview.getMeetingLink() != null ? interview.getMeetingLink() : "https://meet.google.com/hir-rapp-tech")
                .type(typeStr)
                .candidate(CandidateDto.builder()
                        .name(candName)
                        .email(candEmail)
                        .phone(candPhone)
                        .location(candLoc)
                        .linkedin(candLinkedin)
                        .status(candStatus)
                        .initials(initials)
                        .color(color)
                        .aiMatchScore(matchScore)
                        .build())
                .interviewers(ivList)
                .timeline(timelineList)
                .build();
    }

    private static String getInitials(String name) {
        if (name == null || name.isBlank()) return "NA";
        String[] parts = name.trim().split("\\s+");
        if (parts.length == 1) return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        return (parts[0].substring(0, 1) + parts[parts.length - 1].substring(0, 1)).toUpperCase();
    }

    private static String getAvatarColor(String name) {
        if (name == null || name.isBlank()) return "#2563EB";
        int hash = Math.abs(name.hashCode());
        String[] colors = new String[]{"#2563EB", "#059669", "#D97706", "#DC2626", "#7C3AED", "#DB2777"};
        return colors[hash % colors.length];
    }

    public String getMeetingUrl() {
        return meetingLink;
    }
}
