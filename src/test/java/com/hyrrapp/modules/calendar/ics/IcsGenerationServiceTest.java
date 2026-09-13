package com.hyrrapp.modules.calendar.ics;

import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.calendar.ics.impl.IcsGenerationServiceImpl;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IcsGenerationServiceTest {

    private IcsGenerationService icsGenerationService;

    @BeforeEach
    void setUp() {
        icsGenerationService = new IcsGenerationServiceImpl();
    }

    @Test
    @DisplayName("IcsGenerationService: should generate valid RFC 5545 iCalendar content with stable UID and fields")
    void testGenerateIcsSuccess() {
        JobApplication application = JobApplication.builder()
                .id(1L)
                .companyName("Acme Corp")
                .jobTitle("Principal Engineer")
                .build();

        Interview interview = Interview.builder()
                .id(42L)
                .application(application)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.of(2026, 9, 10, 14, 0, 0))
                .durationMinutes(45)
                .meetingLink("https://meet.google.com/abc-defg-hij")
                .interviewerName("John Doe")
                .notes("Review system design and algorithms")
                .build();

        String ics = icsGenerationService.generateIcs(interview);

        assertThat(ics).isNotNull();
        assertThat(ics).contains("BEGIN:VCALENDAR");
        assertThat(ics).contains("VERSION:2.0");
        assertThat(ics).contains("BEGIN:VEVENT");
        assertThat(ics).contains("UID:interview-42@hyrrapp.com");
        assertThat(ics).contains("DTSTART:20260910T140000Z");
        assertThat(ics).contains("DTEND:20260910T144500Z");
        assertThat(ics).contains("SUMMARY:Interview - Acme Corp - Principal Engineer (TECHNICAL)");
        assertThat(ics).contains("STATUS:CONFIRMED");
        assertThat(ics).contains("LOCATION:https://meet.google.com/abc-defg-hij");
        assertThat(ics).contains("END:VEVENT");
        assertThat(ics).contains("END:VCALENDAR");
    }

    @Test
    @DisplayName("IcsGenerationService: should escape commas, semicolons, backslashes, and newlines in text fields")
    void testEscapeIcsCharacters() {
        JobApplication application = JobApplication.builder()
                .companyName("Acme, Inc.; Systems \\ Tech")
                .jobTitle("Developer")
                .build();

        Interview interview = Interview.builder()
                .id(50L)
                .application(application)
                .round(InterviewRound.HR)
                .interviewType(InterviewType.PHONE)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.of(2026, 9, 15, 10, 0, 0))
                .durationMinutes(30)
                .notes("Line 1\nLine 2, with comma; and semicolon")
                .build();

        String ics = icsGenerationService.generateIcs(interview);

        assertThat(ics).contains("Acme\\, Inc.\\; Systems \\\\ Tech");
        assertThat(ics).contains("Line 1\\nLine 2\\, with comma\\; and semicolon");
    }

    @Test
    @DisplayName("IcsGenerationService: should throw IllegalArgumentException when interview is null")
    void testNullInterviewThrows() {
        assertThatThrownBy(() -> icsGenerationService.generateIcs(null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
