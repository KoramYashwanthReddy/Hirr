package com.hyrrapp.modules.calendar.ics.impl;

import com.hyrrapp.modules.calendar.ics.IcsGenerationService;
import com.hyrrapp.modules.interview.entity.Interview;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Service
public class IcsGenerationServiceImpl implements IcsGenerationService {

    private static final DateTimeFormatter ICS_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    @Override
    public String generateIcs(Interview interview) {
        if (interview == null) {
            throw new IllegalArgumentException("Interview must not be null");
        }

        String company = interview.getApplication() != null && interview.getApplication().getCompanyName() != null
                ? interview.getApplication().getCompanyName()
                : "Company";

        String jobTitle = interview.getApplication() != null && interview.getApplication().getJobTitle() != null
                ? interview.getApplication().getJobTitle()
                : "Position";

        String round = interview.getRound() != null ? interview.getRound().name() : "INTERVIEW";
        String summary = String.format("Interview - %s - %s (%s)", company, jobTitle, round);

        LocalDateTime start = interview.getScheduledAt() != null ? interview.getScheduledAt() : LocalDateTime.now();
        int durationMinutes = interview.getDurationMinutes() != null ? interview.getDurationMinutes() : 60;
        LocalDateTime end = start.plusMinutes(durationMinutes);

        String dtStamp = LocalDateTime.now(ZoneOffset.UTC).format(ICS_DATE_FORMAT);
        String dtStart = start.atOffset(ZoneOffset.UTC).format(ICS_DATE_FORMAT);
        String dtEnd = end.atOffset(ZoneOffset.UTC).format(ICS_DATE_FORMAT);

        String location = "";
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            location = interview.getMeetingLink();
        } else if (interview.getLocation() != null && !interview.getLocation().isBlank()) {
            location = interview.getLocation();
        }

        StringBuilder description = new StringBuilder();
        description.append("Company: ").append(company).append("\n");
        description.append("Position: ").append(jobTitle).append("\n");
        description.append("Round: ").append(round).append("\n");
        if (interview.getInterviewType() != null) {
            description.append("Type: ").append(interview.getInterviewType().name()).append("\n");
        }
        if (interview.getInterviewerName() != null && !interview.getInterviewerName().isBlank()) {
            description.append("Interviewer: ").append(interview.getInterviewerName()).append("\n");
        }
        if (interview.getMeetingLink() != null && !interview.getMeetingLink().isBlank()) {
            description.append("Meeting Link: ").append(interview.getMeetingLink()).append("\n");
        }
        if (interview.getNotes() != null && !interview.getNotes().isBlank()) {
            description.append("Notes: ").append(interview.getNotes()).append("\n");
        }

        String status = switch (interview.getStatus()) {
            case CANCELLED -> "CANCELLED";
            case COMPLETED -> "CONFIRMED";
            default -> "CONFIRMED";
        };

        StringBuilder ics = new StringBuilder();
        ics.append("BEGIN:VCALENDAR\r\n");
        ics.append("VERSION:2.0\r\n");
        ics.append("PRODID:-//HYRRAPP//Job Application Management System//EN\r\n");
        ics.append("CALSCALE:GREGORIAN\r\n");
        ics.append("METHOD:PUBLISH\r\n");
        ics.append("BEGIN:VEVENT\r\n");
        ics.append("UID:interview-").append(interview.getId()).append("@hyrrapp.com\r\n");
        ics.append("DTSTAMP:").append(dtStamp).append("\r\n");
        ics.append("DTSTART:").append(dtStart).append("\r\n");
        ics.append("DTEND:").append(dtEnd).append("\r\n");
        ics.append("SUMMARY:").append(escapeIcs(summary)).append("\r\n");
        ics.append("DESCRIPTION:").append(escapeIcs(description.toString())).append("\r\n");
        if (!location.isBlank()) {
            ics.append("LOCATION:").append(escapeIcs(location)).append("\r\n");
        }
        ics.append("STATUS:").append(status).append("\r\n");
        ics.append("END:VEVENT\r\n");
        ics.append("END:VCALENDAR\r\n");

        return ics.toString();
    }

    private String escapeIcs(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }
}
