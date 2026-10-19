package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CalendarPrivacySarExportDto {

    private String subjectEmail;

    private String subjectName;

    private Long companyId;

    private String companyName;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime exportedAt;

    private String exportedBy;

    private int totalEvents;

    @Builder.Default
    private List<SubjectCalendarEventEntry> events = new ArrayList<>();

    private int totalAttendances;

    @Builder.Default
    private List<SubjectAttendanceEntry> attendances = new ArrayList<>();

    private int totalInterviews;

    @Builder.Default
    private List<SubjectInterviewEntry> interviews = new ArrayList<>();

    private String complianceNotice;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubjectCalendarEventEntry {
        private Long eventId;
        private String title;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String timezone;
        private String status;
        private String role;
        private String meetingProvider;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubjectAttendanceEntry {
        private Long attendanceId;
        private Long eventId;
        private String status;
        private LocalDateTime checkInTime;
        private LocalDateTime checkOutTime;
        private String notes;
        private LocalDateTime recordedAt;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SubjectInterviewEntry {
        private Long interviewId;
        private String jobTitle;
        private String interviewRound;
        private LocalDateTime scheduledAt;
        private String status;
    }
}
