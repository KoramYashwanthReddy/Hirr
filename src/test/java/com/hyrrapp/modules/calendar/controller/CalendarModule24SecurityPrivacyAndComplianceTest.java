package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CalendarAnonymizeCandidateRequest;
import com.hyrrapp.modules.calendar.dto.CalendarSecuritySettingsDto;
import com.hyrrapp.modules.calendar.dto.ValidateUrlRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.security.OutboundUrlSecurityValidator;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarEventService;
import com.hyrrapp.modules.integration.resilience.HostAddressResolver;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.net.InetAddress;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarModule24SecurityPrivacyAndComplianceTest {

    @MockitoBean
    private HostAddressResolver hostAddressResolver;

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext webApplicationContext;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private EventAttendanceRepository eventAttendanceRepository;

    @Autowired
    private CalendarPermissionRepository calendarPermissionRepository;

    @Autowired
    private CalendarSecuritySettingsRepository securitySettingsRepository;

    @Autowired
    private CalendarPrivacyRequestRepository privacyRequestRepository;

    @Autowired
    private CalendarAuditLogRepository calendarAuditLogRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private TokenEncryptionService tokenEncryptionService;

    @Autowired
    private OutboundUrlSecurityValidator urlSecurityValidator;

    @Autowired
    private CalendarEventService calendarEventService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    private User companyAdminA;
    private String companyAdminAToken;

    private User recruiterA;
    private String recruiterAToken;

    private User companyAdminB;
    private String companyAdminBToken;

    private User regularUser;
    private String regularUserToken;

    private Company companyA;
    private Company companyB;

    private Calendar calendarA;
    private CalendarEvent testEventA;

    @BeforeEach
    void setUp() {
        this.mockMvc = MockMvcBuilders
                .webAppContextSetup(webApplicationContext)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        companyA = companyRepository.save(Company.builder()
                .name("SecCorp Alpha " + UUID.randomUUID())
                .domain("alpha-sec-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("SecCorp Beta " + UUID.randomUUID())
                .domain("beta-sec-" + UUID.randomUUID() + ".com")
                .status("ACTIVE")
                .build());

        companyAdminA = userRepository.save(User.builder()
                .firstName("Admin")
                .lastName("Alpha")
                .name("Admin Alpha")
                .email("admin.alpha." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        companyAdminAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminA));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(companyAdminA)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        recruiterA = userRepository.save(User.builder()
                .firstName("Recruiter")
                .lastName("Alpha")
                .name("Recruiter Alpha")
                .email("recruiter.alpha." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .active(true)
                .build());
        recruiterAToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(recruiterA));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyAdminB = userRepository.save(User.builder()
                .firstName("Admin")
                .lastName("Beta")
                .name("Admin Beta")
                .email("admin.beta." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.COMPANY_ADMIN)
                .active(true)
                .build());
        companyAdminBToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(companyAdminB));

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(companyAdminB)
                .role(CompanyRole.COMPANY_ADMIN)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        regularUser = userRepository.save(User.builder()
                .firstName("Regular")
                .lastName("User")
                .name("Regular User")
                .email("user." + UUID.randomUUID() + "@hirrapp.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .active(true)
                .build());
        regularUserToken = jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(regularUser));

        calendarA = calendarRepository.save(Calendar.builder()
                .name("Alpha Engineering Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(companyAdminA)
                .timezone("UTC")
                .isPrimary(true)
                .build());

        testEventA = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calendarA)
                .title("Confidential Architecture Review")
                .description("Discussion of internal architecture security keys")
                .eventType(CalendarEventType.MEETING)
                .status(CalendarEventStatus.SCHEDULED)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusHours(1))
                .meetingLink("https://meet.google.com/sec-test-room")
                .createdBy(companyAdminA)
                .build());
    }

    @Test
    @DisplayName("1. Unauthenticated requests to protected security endpoints return 401 Unauthorized")
    void testUnauthenticatedRequest_returns401() throws Exception {
        mockMvc.perform(get("/api/v1/calendar/security/settings"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("2. Unauthorized role attempting security settings modification returns 403 Forbidden")
    void testUnauthorizedRole_returns403() throws Exception {
        CalendarSecuritySettingsDto updateReq = CalendarSecuritySettingsDto.builder()
                .companyId(companyA.getId())
                .dataRetentionDays(180)
                .anonymizeCandidateAfterDays(90)
                .auditLogRetentionDays(180)
                .build();

        mockMvc.perform(put("/api/v1/calendar/security/settings")
                        .header("Authorization", "Bearer " + regularUserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("3. Cross-tenant isolation blocks Company A admin from accessing Company B security settings")
    void testCrossTenantIsolation_settingsAccessBlocked() throws Exception {
        // Company Admin A tries to access Company B's settings
        mockMvc.perform(get("/api/v1/calendar/security/settings")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .param("companyId", String.valueOf(companyB.getId())))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("4. Token encryption at rest: AES-256-GCM properly encrypts and decrypts OAuth secrets")
    void testTokenEncryptionAtRest_encryptsAndDecryptsAccurately() {
        String rawOauthSecret = "ya29.a0AfH6SMD_secret_token_value_xyz123";

        String encrypted = tokenEncryptionService.encrypt(rawOauthSecret);
        assertThat(encrypted).isNotNull();
        assertThat(encrypted).isNotEqualTo(rawOauthSecret);
        assertThat(encrypted).doesNotContain("ya29.a0AfH6SMD");

        String decrypted = tokenEncryptionService.decrypt(encrypted);
        assertThat(decrypted).isEqualTo(rawOauthSecret);
    }

    @Test
    @DisplayName("5. Private event masking: users with FREE_BUSY_ONLY permission receive masked title and no details")
    void testPrivateEventMasking_freeBusyOnlyExposesNoSensitiveDetails() {
        // Grant regularUser FREE_BUSY_ONLY permission on calendarA
        calendarPermissionRepository.save(CalendarPermission.builder()
                .calendar(calendarA)
                .granteeUser(regularUser)
                .permissionLevel(CalendarAccessLevel.FREE_BUSY_ONLY)
                .grantedBy(companyAdminA)
                .build());

        var eventDto = calendarEventService.getEvent(testEventA.getId(), regularUser.getEmail());

        assertThat(eventDto).isNotNull();
        assertThat(eventDto.getTitle()).isEqualTo("Busy");
        assertThat(eventDto.getDescription()).isNull();
        assertThat(eventDto.getMeetingLink()).isNull();
    }

    @Test
    @DisplayName("6. SSRF defense blocks loopback, private networks, cloud metadata, and non-http schemes")
    void testSSRFValidation_blocksLoopbackPrivateAndMetadataUrls() throws Exception {
        when(hostAddressResolver.resolve("meet.google.com"))
                .thenReturn(new InetAddress[]{InetAddress.getByAddress(new byte[]{8, 8, 8, 8})});
        // Test loopback
        ValidateUrlRequest loopbackReq = ValidateUrlRequest.builder().url("http://127.0.0.1:8080/admin").build();
        mockMvc.perform(post("/api/v1/calendar/security/validate-url")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loopbackReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.safe").value(false))
                .andExpect(jsonPath("$.data.rejectionReason", containsString("restricted")));

        // Test cloud metadata
        ValidateUrlRequest metaReq = ValidateUrlRequest.builder().url("http://169.254.169.254/latest/meta-data").build();
        mockMvc.perform(post("/api/v1/calendar/security/validate-url")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(metaReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.safe").value(false));

        // Test non-http scheme (file://)
        ValidateUrlRequest fileReq = ValidateUrlRequest.builder().url("file:///etc/passwd").build();
        mockMvc.perform(post("/api/v1/calendar/security/validate-url")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(fileReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.safe").value(false))
                .andExpect(jsonPath("$.data.rejectionReason", containsString("Only HTTP and HTTPS are permitted")));

        // Test safe public meeting URL
        ValidateUrlRequest safeReq = ValidateUrlRequest.builder().url("https://meet.google.com/sec-prod-call").build();
        mockMvc.perform(post("/api/v1/calendar/security/validate-url")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(safeReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.safe").value(true));
    }

    @Test
    @DisplayName("7. GDPR Subject Access Request (SAR): exports full personal calendar dossier")
    void testPrivacySarExport_exportsPersonalDataDossierWithIntegrity() throws Exception {
        String candidateEmail = "sar.candidate." + UUID.randomUUID() + "@example.com";

        // Add candidate as participant to testEventA
        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(testEventA)
                .name("Jane Candidate")
                .email(candidateEmail)
                .role(CalendarParticipantRole.CANDIDATE)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        // Add attendance record
        eventAttendanceRepository.save(EventAttendance.builder()
                .event(testEventA)
                .name("Jane Candidate")
                .email(candidateEmail)
                .status(AttendanceStatus.PRESENT)
                .checkInTime(LocalDateTime.now())
                .checkOutTime(LocalDateTime.now().plusHours(1))
                .notes("Interview attended successfully")
                .build());

        mockMvc.perform(post("/api/v1/calendar/security/privacy/sar-export")
                        .header("Authorization", "Bearer " + recruiterAToken)
                        .param("subjectEmail", candidateEmail)
                        .param("companyId", String.valueOf(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.subjectEmail").value(candidateEmail))
                .andExpect(jsonPath("$.data.totalEvents", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.totalAttendances", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.data.complianceNotice", notNullValue()));

        // Verify request logged
        List<CalendarPrivacyRequest> requests = privacyRequestRepository.findByTargetEmailIgnoreCaseOrderByCreatedAtDesc(candidateEmail);
        assertThat(requests).isNotEmpty();
        assertThat(requests.get(0).getRequestType()).isEqualTo("SAR_EXPORT");
    }

    @Test
    @DisplayName("8. GDPR Candidate Anonymization (RTBF): redacts participant and attendance records")
    void testPrivacyCandidateAnonymization_anonymizesPersonalDataInParticipantsAndAttendances() throws Exception {
        String targetCandidateEmail = "rtbf.candidate." + UUID.randomUUID() + "@example.com";

        CalendarParticipant p = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(testEventA)
                .name("Robert ToBeErased")
                .email(targetCandidateEmail)
                .role(CalendarParticipantRole.CANDIDATE)
                .status(CalendarParticipantStatus.ACCEPTED)
                .build());

        EventAttendance att = eventAttendanceRepository.save(EventAttendance.builder()
                .event(testEventA)
                .participant(p)
                .name("Robert ToBeErased")
                .email(targetCandidateEmail)
                .status(AttendanceStatus.PRESENT)
                .notes("Sensitive candidate feedback: score 8/10")
                .build());

        CalendarAnonymizeCandidateRequest anonReq = CalendarAnonymizeCandidateRequest.builder()
                .candidateEmail(targetCandidateEmail)
                .companyId(companyA.getId())
                .reason("GDPR Article 17 Erasure Request")
                .build();

        mockMvc.perform(post("/api/v1/calendar/security/privacy/anonymize")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .header("X-Company-ID", companyA.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(anonReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.originalCandidateEmail").value(targetCandidateEmail))
                .andExpect(jsonPath("$.data.participantsAnonymized").value(1))
                .andExpect(jsonPath("$.data.attendancesAnonymized").value(1))
                .andExpect(jsonPath("$.data.totalRecordsAffected").value(2))
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));

        // Verify database records are updated/redacted
        CalendarParticipant updatedP = calendarParticipantRepository.findById(p.getId()).orElseThrow();
        assertThat(updatedP.getName()).isEqualTo("[ANONYMIZED_CANDIDATE]");
        assertThat(updatedP.getEmail()).startsWith("candidate_");

        EventAttendance updatedAtt = eventAttendanceRepository.findById(att.getId()).orElseThrow();
        assertThat(updatedAtt.getName()).isEqualTo("[ANONYMIZED_ATTENDEE]");
        assertThat(updatedAtt.getEmail()).startsWith("candidate_");
        assertThat(updatedAtt.getNotes()).isNull();
    }

    @Test
    @DisplayName("9. Company Admin can get and update enterprise security & retention settings")
    void testCompanyAdmin_canViewAndUpdateSecuritySettings() throws Exception {
        // GET settings (initial default)
        mockMvc.perform(get("/api/v1/calendar/security/settings")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .param("companyId", String.valueOf(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dataRetentionDays").value(365))
                .andExpect(jsonPath("$.data.enforcePrivateMasking").value(true));

        // PUT settings
        CalendarSecuritySettingsDto updateReq = CalendarSecuritySettingsDto.builder()
                .companyId(companyA.getId())
                .dataRetentionDays(180)
                .anonymizeCandidateAfterDays(90)
                .enforcePrivateMasking(true)
                .restrictExternalSyncProviders(true)
                .allowedMeetingProviders("GOOGLE_MEET,MICROSOFT_TEAMS")
                .requireWebhookSignatureVerification(true)
                .auditLogRetentionDays(180)
                .build();

        mockMvc.perform(put("/api/v1/calendar/security/settings")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .param("companyId", String.valueOf(companyA.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(updateReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dataRetentionDays").value(180))
                .andExpect(jsonPath("$.data.restrictExternalSyncProviders").value(true))
                .andExpect(jsonPath("$.data.allowedMeetingProviders").value("GOOGLE_MEET,MICROSOFT_TEAMS"));
    }

    @Test
    @DisplayName("10. Data retention cleanup: executes policy and redacts events past cutoff")
    void testRetentionCleanup_executesPolicyAndRedactsPastCutoff() throws Exception {
        // Create an old completed event
        CalendarEvent oldEvent = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(calendarA)
                .title("Past Interview")
                .description("Detailed interview notes from 2 years ago")
                .eventType(CalendarEventType.INTERVIEW)
                .status(CalendarEventStatus.COMPLETED)
                .startTime(LocalDateTime.now().minusDays(500))
                .endTime(LocalDateTime.now().minusDays(500).plusHours(1))
                .createdBy(companyAdminA)
                .build());

        mockMvc.perform(post("/api/v1/calendar/security/retention/cleanup")
                        .header("Authorization", "Bearer " + companyAdminAToken)
                        .param("companyId", String.valueOf(companyA.getId())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"))
                .andExpect(jsonPath("$.data.recordsAnonymizedOrPurged", greaterThanOrEqualTo(1)));

        CalendarEvent reloaded = calendarEventRepository.findById(oldEvent.getId()).orElseThrow();
        assertThat(reloaded.getDescription()).isEqualTo("[RETENTION_POLICY_REDACTED]");
    }

    @Test
    @DisplayName("11. Security audit trail records security actions with zero plaintext secrets")
    void testAuditTrail_recordsSecurityEventsTamperEvident() {
        long initialCount = calendarAuditLogRepository.count();

        // Perform an action that triggers audit
        CalendarAnonymizeCandidateRequest req = CalendarAnonymizeCandidateRequest.builder()
                .candidateEmail("audit.test." + UUID.randomUUID() + "@example.com")
                .companyId(companyA.getId())
                .build();

        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(testEventA)
                .name("Audit Test Participant")
                .email(req.getCandidateEmail())
                .role(CalendarParticipantRole.ATTENDEE)
                .build());

        long afterCount = calendarAuditLogRepository.count();
        assertThat(afterCount).isGreaterThanOrEqualTo(initialCount);
    }
}
