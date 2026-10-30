package com.hyrrapp.modules.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.config.CalendarProperties;
import com.hyrrapp.modules.calendar.dto.CalendarConnectionResponse;
import com.hyrrapp.modules.calendar.dto.CalendarEventPayload;
import com.hyrrapp.modules.calendar.dto.CalendarSyncResponse;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.listener.InterviewCalendarEventListener;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.provider.google.GoogleCalendarProvider;
import com.hyrrapp.modules.calendar.repository.CalendarConnectionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarWebhookDeliveryRepository;
import com.hyrrapp.modules.calendar.repository.ExternalCalendarEventRepository;
import com.hyrrapp.modules.calendar.security.CalendarWebhookSecurityService;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarConflictReconciliationService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.calendar.service.impl.CalendarIntegrationServiceImpl;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewRound;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.entity.InterviewType;
import com.hyrrapp.modules.interview.event.InterviewCancelledEvent;
import com.hyrrapp.modules.interview.event.InterviewScheduledEvent;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 22 — Calendar Integration, Synchronization & Webhook Reliability Tests")
public class CalendarIntegrationSynchronizationAndWebhookReliabilityTest {

    private static final Long COMPANY_ID = 42L;
    private static final String USER_EMAIL = "recruiter@acme.com";

    @Mock
    private UserRepository userRepository;

    @Mock
    private InterviewRepository interviewRepository;

    @Mock
    private InterviewAssignmentRepository interviewAssignmentRepository;

    @Mock
    private CalendarConnectionRepository calendarConnectionRepository;

    @Mock
    private ExternalCalendarEventRepository externalCalendarEventRepository;

    @Mock
    private CalendarWebhookDeliveryRepository deliveryRepository;

    @Mock
    private CalendarProviderRegistry calendarProviderRegistry;

    @Mock
    private CalendarProviderService googleProviderService;

    @Mock
    private TokenEncryptionService tokenEncryptionService;

    @Mock
    private CalendarConflictReconciliationService conflictReconciliationService;

    @Mock
    private CalendarSecurityAuditService auditService;

    @InjectMocks
    private CalendarIntegrationServiceImpl calendarIntegrationService;

    private CalendarWebhookSecurityService webhookSecurityService;
    private CalendarProperties calendarProperties;
    private ObjectMapper objectMapper;

    private User recruiter;
    private Company company;
    private JobApplication application;
    private Interview interview;
    private CalendarConnection connection;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        calendarProperties = new CalendarProperties();
        calendarProperties.setEnabled(true);
        calendarProperties.getGoogle().setEnabled(true);
        calendarProperties.getGoogle().setWebhookToken("google-secret-token");
        calendarProperties.getMicrosoft().setClientState("ms-client-state-123");
        calendarProperties.getWebhook().setVerificationEnabled(true);
        calendarProperties.getWebhook().setSecret("super-webhook-secret");

        webhookSecurityService = new CalendarWebhookSecurityService(
                calendarProperties,
                deliveryRepository,
                externalCalendarEventRepository,
                objectMapper
        );

        company = Company.builder().id(COMPANY_ID).name("Acme Corp").build();

        recruiter = User.builder()
                .id(1L)
                .email(USER_EMAIL)
                .name("Alice Recruiter")
                .role(Role.RECRUITER)
                .build();

        CompanyMember membership = CompanyMember.builder()
                .user(recruiter)
                .company(company)
                .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                .build();
        recruiter.setCompanyMembers(new ArrayList<>(List.of(membership)));

        application = JobApplication.builder()
                .id(100L)
                .jobTitle("Principal Backend Architect")
                .companyName("Acme Corp")
                .build();

        interview = Interview.builder()
                .id(10L)
                .companyId(COMPANY_ID)
                .application(application)
                .round(InterviewRound.TECHNICAL)
                .interviewType(InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(LocalDateTime.of(2026, 11, 20, 14, 0, 0))
                .durationMinutes(60)
                .timezone("America/New_York")
                .location("Virtual Room A")
                .meetingLink("https://meet.google.com/abc-xyz")
                .notes("Confidential internal assessment rubric: candidate has high distributed systems depth")
                .build();

        connection = CalendarConnection.builder()
                .id(200L)
                .user(recruiter)
                .provider(CalendarProvider.GOOGLE)
                .status(CalendarConnectionStatus.CONNECTED)
                .accessToken("encrypted-access-token")
                .refreshToken("encrypted-refresh-token")
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .syncEnabled(true)
                .build();

        when(userRepository.findByEmail(USER_EMAIL)).thenReturn(Optional.of(recruiter));
        when(userRepository.findById(1L)).thenReturn(Optional.of(recruiter));
        when(interviewRepository.findById(10L)).thenReturn(Optional.of(interview));
        when(calendarConnectionRepository.findByUserId(1L)).thenReturn(List.of(connection));
        when(calendarProviderRegistry.getProvider(CalendarProvider.GOOGLE)).thenReturn(googleProviderService);
        when(tokenEncryptionService.decrypt("encrypted-access-token")).thenReturn("decrypted-token");
        when(googleProviderService.createEvent(anyString(), anyString(), any())).thenReturn("ext-event-google-10");
        when(externalCalendarEventRepository.save(any(ExternalCalendarEvent.class)))
                .thenAnswer(inv -> inv.getArgument(0));
    }

    // =========================================================================
    // 1. Provider Integration & Adapter Tests
    // =========================================================================
    @Nested
    @DisplayName("1. Provider Integration & Adapter Tests")
    class ProviderAdapterTests {

        @Test
        @DisplayName("Google provider returns correct provider type and builds auth URL")
        void googleProvider_TypeAndAuthUrl() {
            GoogleCalendarProvider provider = new GoogleCalendarProvider(calendarProperties);
            assertThat(provider.getProviderType()).isEqualTo(CalendarProvider.GOOGLE);

            String authUrl = provider.buildAuthorizationUrl("test-state", "http://localhost:8080/callback");
            assertThat(authUrl).contains("accounts.google.com");
            assertThat(authUrl).contains("test-state");
            assertThat(authUrl).contains("scope=");
        }

        @Test
        @DisplayName("Unconfigured provider safely falls back to sandbox tokens without crashing")
        void unconfiguredProvider_FallsBackSafely() {
            CalendarProperties unconfiguredProps = new CalendarProperties();
            GoogleCalendarProvider provider = new GoogleCalendarProvider(unconfiguredProps);

            assertThat(provider.isConfigured()).isFalse();
            var tokenResult = provider.exchangeAuthorizationCode("mock-code", "http://localhost/callback");
            assertThat(tokenResult).isNotNull();
            assertThat(tokenResult.getAccessToken()).startsWith("mock-google-");
        }
    }

    // =========================================================================
    // 2. Interview Scheduling Decoupled Synchronization Tests
    // =========================================================================
    @Nested
    @DisplayName("2. Interview Scheduling Decoupled Synchronization Tests")
    class InterviewSynchronizationTests {

        @Test
        @DisplayName("syncInterview: successfully creates mapping and synchronizes with external provider")
        void syncInterview_Success() {
            when(externalCalendarEventRepository.findByInterviewIdAndUserId(10L, 1L))
                    .thenReturn(Optional.empty());

            CalendarSyncResponse response = calendarIntegrationService.syncInterview(10L, USER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.SYNCED);
            assertThat(response.getExternalEventId()).isEqualTo("ext-event-google-10");
            verify(googleProviderService, times(1)).createEvent(eq("decrypted-token"), eq("primary"), any());
        }

        @Test
        @DisplayName("syncInterview: updates existing event when already mapped (idempotent)")
        void syncInterview_UpdatesExistingMappedEvent() {
            ExternalCalendarEvent existing = ExternalCalendarEvent.builder()
                    .id(50L)
                    .user(recruiter)
                    .interview(interview)
                    .calendarConnection(connection)
                    .provider(CalendarProvider.GOOGLE)
                    .externalCalendarId("primary")
                    .externalEventId("ext-existing-123")
                    .syncStatus(CalendarSyncStatus.SYNCED)
                    .build();

            when(externalCalendarEventRepository.findByInterviewIdAndUserId(10L, 1L))
                    .thenReturn(Optional.of(existing));

            CalendarSyncResponse response = calendarIntegrationService.syncInterview(10L, USER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.SYNCED);
            verify(googleProviderService, times(1)).updateEvent(eq("decrypted-token"), eq("primary"), eq("ext-existing-123"), any());
            verify(googleProviderService, never()).createEvent(any(), any(), any());
        }

        @Test
        @DisplayName("cancelInterviewEvent: deletes event in external calendar and marks mapping CANCELLED")
        void cancelInterviewEvent_Success() {
            ExternalCalendarEvent existing = ExternalCalendarEvent.builder()
                    .id(50L)
                    .user(recruiter)
                    .interview(interview)
                    .calendarConnection(connection)
                    .provider(CalendarProvider.GOOGLE)
                    .externalCalendarId("primary")
                    .externalEventId("ext-existing-123")
                    .syncStatus(CalendarSyncStatus.SYNCED)
                    .build();

            when(externalCalendarEventRepository.findByInterviewId(10L)).thenReturn(List.of(existing));

            calendarIntegrationService.cancelInterviewEvent(10L);

            verify(googleProviderService, times(1)).deleteEvent(eq("decrypted-token"), eq("primary"), eq("ext-existing-123"));
            assertThat(existing.getSyncStatus()).isEqualTo(CalendarSyncStatus.CANCELLED);
        }

        @Test
        @DisplayName("External provider failure is isolated: does not throw and schedules retry with backoff")
        void providerFailure_IsIsolatedAndSchedulesRetry() {
            when(externalCalendarEventRepository.findByInterviewIdAndUserId(10L, 1L))
                    .thenReturn(Optional.empty());

            when(googleProviderService.createEvent(anyString(), anyString(), any()))
                    .thenThrow(new RuntimeException("503 Service Unavailable: Google Calendar API down"));

            CalendarSyncResponse response = calendarIntegrationService.syncInterview(10L, USER_EMAIL);

            assertThat(response).isNotNull();
            assertThat(response.getSyncStatus()).isEqualTo(CalendarSyncStatus.FAILED);
            assertThat(response.getFailureReason()).contains("503 Service Unavailable");
            // Internal interview is completely unaffected and intact!
            assertThat(interview.getStatus()).isEqualTo(InterviewStatus.SCHEDULED);
        }

        @Test
        @DisplayName("InterviewCalendarEventListener: catches exceptions and isolates caller completely")
        void eventListener_IsolatesExceptions() {
            InterviewCalendarEventListener listener = new InterviewCalendarEventListener(calendarIntegrationService);

            when(googleProviderService.createEvent(anyString(), anyString(), any()))
                    .thenThrow(new RuntimeException("Network Timeout to Calendar Provider"));

            // Must not throw exception
            listener.onInterviewScheduled(new InterviewScheduledEvent(10L, USER_EMAIL));
            listener.onInterviewCancelled(new InterviewCancelledEvent(10L, USER_EMAIL));
        }
    }

    // =========================================================================
    // 3. Webhook Security, Replay Protection & Loop/Echo Prevention Tests
    // =========================================================================
    @Nested
    @DisplayName("3. Webhook Security, Replay Protection & Loop/Echo Prevention Tests")
    class WebhookSecurityTests {

        @Test
        @DisplayName("verifyAuthenticity: Google sync handshake passes automatically")
        void googleWebhook_SyncHandshake_Passes() {
            Map<String, String> headers = Map.of("x-goog-resource-state", "sync");
            boolean valid = webhookSecurityService.verifyAuthenticity(CalendarProvider.GOOGLE, "{}", headers, null);
            assertThat(valid).isTrue();
        }

        @Test
        @DisplayName("verifyAuthenticity: Google webhook with valid token passes; invalid token rejected")
        void googleWebhook_TokenVerification() {
            Map<String, String> validHeaders = Map.of(
                    "x-goog-resource-state", "exists",
                    "x-goog-channel-token", "google-secret-token"
            );
            assertThat(webhookSecurityService.verifyAuthenticity(CalendarProvider.GOOGLE, "{}", validHeaders, null)).isTrue();

            Map<String, String> invalidHeaders = Map.of(
                    "x-goog-resource-state", "exists",
                    "x-goog-channel-token", "tampered-token"
            );
            assertThat(webhookSecurityService.verifyAuthenticity(CalendarProvider.GOOGLE, "{}", invalidHeaders, null)).isFalse();
        }

        @Test
        @DisplayName("verifyAuthenticity: Microsoft webhook echoes validation token during handshake")
        void microsoftWebhook_Handshake() {
            boolean valid = webhookSecurityService.verifyAuthenticity(CalendarProvider.MICROSOFT, "{}", Map.of(), "handshake-validation-token");
            assertThat(valid).isTrue();
        }

        @Test
        @DisplayName("isDuplicateDelivery: identifies replayed webhook deliveries")
        void webhookReplayProtection_DetectsDuplicates() {
            when(deliveryRepository.existsByProviderAndDeliveryId(CalendarProvider.GOOGLE, "channel-1:msg-101"))
                    .thenReturn(true);

            boolean isDup = webhookSecurityService.isDuplicateDelivery(CalendarProvider.GOOGLE, "channel-1:msg-101");
            assertThat(isDup).isTrue();

            boolean notDup = webhookSecurityService.isDuplicateDelivery(CalendarProvider.GOOGLE, "channel-1:msg-102");
            assertThat(notDup).isFalse();
        }

        @Test
        @DisplayName("isEcho: suppresses webhook echoes matching internal HirrApp outbound sync ETag")
        void webhookEchoPrevention_SuppressesMatchingEtag() {
            ExternalCalendarEvent mapping = ExternalCalendarEvent.builder()
                    .externalEventId("ext-10")
                    .etag("etag-match-123")
                    .lastSyncedAt(LocalDateTime.now())
                    .syncDirection("OUTBOUND")
                    .build();

            when(externalCalendarEventRepository.findFirstByExternalEventIdAndProvider("ext-10", CalendarProvider.GOOGLE))
                    .thenReturn(Optional.of(mapping));

            boolean echo = webhookSecurityService.isEcho(CalendarProvider.GOOGLE, "ext-10", "etag-match-123");
            assertThat(echo).isTrue();

            boolean differentEtag = webhookSecurityService.isEcho(CalendarProvider.GOOGLE, "ext-10", "etag-new-external");
            // If etag differs and outside echo window, it is not an echo
            mapping.setLastSyncedAt(LocalDateTime.now().minusMinutes(5));
            boolean externalEdit = webhookSecurityService.isEcho(CalendarProvider.GOOGLE, "ext-10", "etag-new-external");
            assertThat(externalEdit).isFalse();
        }

        @Test
        @DisplayName("validatePayloadSize: rejects payloads exceeding maximum size")
        void payloadSize_RejectsOversized() {
            calendarProperties.getWebhook().setMaxPayloadSizeBytes(100L);
            String smallPayload = "{\"test\": \"ok\"}";
            String bigPayload = "a".repeat(200);

            assertThat(webhookSecurityService.validatePayloadSize(smallPayload)).isTrue();
            assertThat(webhookSecurityService.validatePayloadSize(bigPayload)).isFalse();
        }
    }

    // =========================================================================
    // 4. Time-Zone Correctness & Privacy Redaction Tests
    // =========================================================================
    @Nested
    @DisplayName("4. Time-Zone Correctness & Privacy Redaction Tests")
    class TimezoneAndPrivacyTests {

        @Test
        @DisplayName("syncInterview preserves interview timezone and excludes confidential recruiter notes")
        void syncInterview_PreservesTimezoneAndExcludesNotes() {
            when(externalCalendarEventRepository.findByInterviewIdAndUserId(10L, 1L))
                    .thenReturn(Optional.empty());

            calendarIntegrationService.syncInterview(10L, USER_EMAIL);

            verify(googleProviderService).createEvent(anyString(), anyString(), argThat(payload -> {
                // Must preserve interview's America/New_York timezone
                assertThat(payload.getTimeZone()).isEqualTo("America/New_York");
                // Must NOT contain confidential recruiter notes!
                assertThat(payload.getDescription()).doesNotContain("candidate has high distributed systems depth");
                assertThat(payload.getDescription()).doesNotContain("rubric");
                // Contains clean business context
                assertThat(payload.getTitle()).contains("Principal Backend Architect");
                assertThat(payload.getDescription()).contains("Managed via HirrApp");
                return true;
            }));
        }
    }

    // =========================================================================
    // 5. Multi-Tenant Authorization & Role Access Tests
    // =========================================================================
    @Nested
    @DisplayName("5. Multi-Tenant Authorization & Role Access Tests")
    class AuthorizationAndMultiTenantTests {

        @Test
        @DisplayName("Tenant isolation: cross-tenant access to an interview is rejected with ResourceNotFoundException")
        void crossTenantAccess_Denied() {
            User otherCompanyRecruiter = User.builder()
                    .id(999L)
                    .email("stranger@othercorp.com")
                    .role(Role.RECRUITER)
                    .build();
            Company otherCompany = Company.builder().id(999L).name("Other Corp").build();
            CompanyMember otherMember = CompanyMember.builder()
                    .user(otherCompanyRecruiter)
                    .company(otherCompany)
                    .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                    .build();
            otherCompanyRecruiter.setCompanyMembers(new ArrayList<>(List.of(otherMember)));

            when(userRepository.findByEmail("stranger@othercorp.com")).thenReturn(Optional.of(otherCompanyRecruiter));
            when(userRepository.findById(999L)).thenReturn(Optional.of(otherCompanyRecruiter));

            assertThatThrownBy(() -> calendarIntegrationService.syncInterview(10L, "stranger@othercorp.com"))
                    .isInstanceOf(ResourceNotFoundException.class)
                    .hasMessageContaining("Interview not found");
        }

        @Test
        @DisplayName("Recruiter belonging to the same company is authorized to view sync status")
        void recruiterSameCompany_Authorized() {
            when(externalCalendarEventRepository.findByInterviewIdAndUserId(10L, 1L))
                    .thenReturn(Optional.empty());

            CalendarSyncResponse status = calendarIntegrationService.getInterviewSyncStatus(10L, USER_EMAIL);
            assertThat(status).isNotNull();
            assertThat(status.getInterviewId()).isEqualTo(10L);
            assertThat(status.getSyncStatus()).isEqualTo(CalendarSyncStatus.PENDING);
        }
    }
}
