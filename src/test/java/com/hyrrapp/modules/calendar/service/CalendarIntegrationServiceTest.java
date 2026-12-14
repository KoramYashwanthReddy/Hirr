package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarInfoResponse;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.dto.SelectCalendarRequest;
import com.hyrrapp.modules.calendar.entity.CalendarConnection;
import com.hyrrapp.modules.calendar.entity.CalendarConnectionStatus;
import com.hyrrapp.modules.calendar.entity.CalendarProvider;
import com.hyrrapp.modules.calendar.entity.CalendarSyncStatus;
import com.hyrrapp.modules.calendar.entity.ExternalCalendarEvent;
import com.hyrrapp.modules.calendar.ics.IcsGenerationService;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.impl.CalendarIntegrationServiceImpl;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CalendarIntegrationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private CalendarConnectionRepository calendarConnectionRepository;

    @Mock
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @Mock
    private CalendarProviderRegistry calendarProviderRegistry;

    @Mock
    private TokenEncryptionService tokenEncryptionService;

    @Mock
    private IcsGenerationService icsGenerationService;

    @Mock
    private CalendarProviderService googleProviderService;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarSyncHistoryRepository calendarSyncHistoryRepository;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarEventRepository calendarEventRepository;

    @Mock
    private com.hyrrapp.modules.calendar.repository.CalendarRepository calendarRepository;

    @Mock
    private com.hyrrapp.modules.calendar.service.CalendarAuthorizationService calendarAuthorizationService;

    @InjectMocks
    private CalendarIntegrationServiceImpl calendarIntegrationService;

    private User testUser;
    private JobApplication testApplication;
    private Interview testInterview;
    private CalendarConnection testConnection;

    @BeforeEach
    void setUp() {
        testUser = User.builder()
                .id(1L)
                .email("alice@example.com")
                .role(Role.USER)
                .build();

        testApplication = JobApplication.builder()
                .id(10L)
                .user(testUser)
                .companyName("Meta")
                .jobTitle("Staff Engineer")
                .build();

        testInterview = Interview.builder()
                .id(20L)
                .application(testApplication)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.now().plusDays(2))
                .durationMinutes(60)
                .location("Online")
                .meetingLink("https://meet.google.com/xyz")
                .build();

        testConnection = CalendarConnection.builder()
                .id(100L)
                .user(testUser)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .accessToken("enc-token")
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .build();
    }

    @Test
    @DisplayName("getConnections: should return user's calendar connections")
    void testGetConnections() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(calendarConnectionRepository.findByUserId(1L)).thenReturn(List.of(testConnection));

        List<CalendarConnectionResponse> responses = calendarIntegrationService.getConnections("alice@example.com");

        assertThat(responses).hasSize(1);
        assertThat(responses.get(0).getProvider()).isEqualTo(CalendarProvider.GOOGLE);
    }

    @Test
    @DisplayName("disconnect: should mark connection DISCONNECTED and clear tokens")
    void testDisconnect() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(calendarConnectionRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(testConnection));

        calendarIntegrationService.disconnect(100L, "alice@example.com");

        assertThat(testConnection.getStatus()).isEqualTo(CalendarConnectionStatus.DISCONNECTED);
        assertThat(testConnection.getAccessToken()).isNull();
        verify(calendarConnectionRepository).save(testConnection);
    }

    @Test
    @DisplayName("listCalendars: should return external calendars from provider")
    void testListCalendars() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(calendarConnectionRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(testConnection));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(tokenEncryptionService.decrypt("enc-token")).thenReturn("dec-token");

        CalendarInfoResponse calInfo = CalendarInfoResponse.builder().id("primary").name("Primary").build();
        when(googleProviderService.listCalendars("dec-token")).thenReturn(List.of(calInfo));

        List<CalendarInfoResponse> result = calendarIntegrationService.listCalendars(100L, "alice@example.com");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getId()).isEqualTo("primary");
    }

    @Test
    @DisplayName("selectCalendar: should update selected calendar ID and name")
    void testSelectCalendar() {
        SelectCalendarRequest request = SelectCalendarRequest.builder()
                .calendarId("work-calendar-id")
                .calendarName("Work Calendar")
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(calendarConnectionRepository.findByIdAndUserId(100L, 1L)).thenReturn(Optional.of(testConnection));
        when(calendarConnectionRepository.save(any())).thenReturn(testConnection);

        CalendarConnectionResponse response = calendarIntegrationService.selectCalendar(100L, request, "alice@example.com");

        assertThat(testConnection.getSelectedCalendarId()).isEqualTo("work-calendar-id");
        assertThat(testConnection.getSelectedCalendarName()).isEqualTo("Work Calendar");
    }

    @Test
    @DisplayName("syncInterview: should create external event and persist ExternalCalendarEvent as SYNCED")
    void testSyncInterviewSuccess() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(interviewRepository.findById(20L)).thenReturn(Optional.of(testInterview));
        when(calendarConnectionRepository.findByUserId(1L)).thenReturn(List.of(testConnection));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(tokenEncryptionService.decrypt("enc-token")).thenReturn("dec-token");
        when(externalCalendarEventRepository.findByInterviewIdAndUserId(20L, 1L)).thenReturn(Optional.empty());

        when(googleProviderService.createEvent(eq("dec-token"), eq("primary"), any())).thenReturn("gcal-event-777");

        when(externalCalendarEventRepository.save(any(ExternalCalendarEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        CalendarSyncResponse response = calendarIntegrationService.syncInterview(20L, "alice@example.com");

        assertThat(response).isNotNull();
        assertThat(response.getInterviewId()).isEqualTo(20L);
        assertThat(response.getExternalEventId()).isEqualTo("gcal-event-777");
        assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.SYNCED);
        assertThat(response.getFailureReason()).isNull();
    }

    @Test
    @DisplayName("syncInterview: should update existing event when mapping already exists")
    void testSyncInterviewUpdateExisting() {
        ExternalCalendarEvent existingEvent = ExternalCalendarEvent.builder()
                .id(50L)
                .user(testUser)
                .interview(testInterview)
                .calendarConnection(testConnection)
                .provider(CalendarProvider.GOOGLE)
                .externalEventId("existing-gcal-id")
                .externalCalendarId("primary")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build();

        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(interviewRepository.findById(20L)).thenReturn(Optional.of(testInterview));
        when(calendarConnectionRepository.findByUserId(1L)).thenReturn(List.of(testConnection));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(tokenEncryptionService.decrypt("enc-token")).thenReturn("dec-token");
        when(externalCalendarEventRepository.findByInterviewIdAndUserId(20L, 1L)).thenReturn(Optional.of(existingEvent));
        when(externalCalendarEventRepository.save(any(ExternalCalendarEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        CalendarSyncResponse response = calendarIntegrationService.syncInterview(20L, "alice@example.com");

        assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.SYNCED);
        verify(googleProviderService).updateEvent(eq("dec-token"), eq("primary"), eq("existing-gcal-id"), any());
    }

    @Test
    @DisplayName("syncInterview: should return PENDING CalendarSyncResponse when no connected calendar connection exists")
    void testSyncInterviewNoConnection() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(interviewRepository.findById(20L)).thenReturn(Optional.of(testInterview));
        when(calendarConnectionRepository.findByUserId(1L)).thenReturn(List.of());

        CalendarSyncResponse response = calendarIntegrationService.syncInterview(20L, "alice@example.com");
        assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.PENDING);
        assertThat(response.getFailureReason()).contains("No active calendar connection found");
    }

    @Test
    @DisplayName("generateIcs: should return RFC 5545 iCalendar content for owned interview")
    void testGenerateIcs() {
        when(userRepository.findByEmail("alice@example.com")).thenReturn(Optional.of(testUser));
        when(interviewRepository.findById(20L)).thenReturn(Optional.of(testInterview));
        when(icsGenerationService.generateIcs(testInterview)).thenReturn("BEGIN:VCALENDAR\r\nEND:VCALENDAR\r\n");

        String ics = calendarIntegrationService.generateIcs(20L, "alice@example.com");
        assertThat(ics).contains("BEGIN:VCALENDAR");
    }

    @Test
    @DisplayName("cancelInterviewEvent: should delete provider event and set syncStatus to CANCELLED")
    void testCancelInterviewEvent() {
        ExternalCalendarEvent event = ExternalCalendarEvent.builder()
                .id(60L)
                .interview(testInterview)
                .calendarConnection(testConnection)
                .provider(CalendarProvider.GOOGLE)
                .externalEventId("gcal-to-cancel")
                .externalCalendarId("primary")
                .syncStatus(CalendarSyncStatus.SYNCED)
                .build();

        when(externalCalendarEventRepository.findByInterviewId(20L)).thenReturn(List.of(event));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(tokenEncryptionService.decrypt("enc-token")).thenReturn("dec-token");

        calendarIntegrationService.cancelInterviewEvent(testInterview);

        assertThat(event.getSyncStatus()).isEqualTo(CalendarSyncStatus.CANCELLED);
        verify(googleProviderService).deleteEvent("dec-token", "primary", "gcal-to-cancel");
        verify(externalCalendarEventRepository).save(event);
    }
}
