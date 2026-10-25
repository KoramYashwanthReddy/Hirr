package com.hyrrapp.modules.calendar;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.provider.CalendarProviderRegistry;
import com.hyrrapp.modules.calendar.provider.CalendarProviderService;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.security.TokenEncryptionService;
import com.hyrrapp.modules.calendar.service.CalendarAvailabilityService;
import com.hyrrapp.modules.calendar.service.CalendarIntegrationService;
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
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.*;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@DisplayName("Module 31 — Calendar Integration & Working Hours Sync Test Suite")
public class Module31CalendarAvailabilityIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private Environment environment;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CalendarConnectionRepository calendarConnectionRepository;

    @Autowired
    private AvailabilitySlotRepository availabilitySlotRepository;

    @Autowired
    private UserWorkingHoursRepository workingHoursRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarAvailabilityService availabilityService;

    @Autowired
    private CalendarIntegrationService calendarIntegrationService;

    @Autowired
    private CalendarProviderRegistry providerRegistry;

    @Autowired
    private TokenEncryptionService tokenEncryptionService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;
    private User recruiterA;
    private User recruiterB;
    private Company companyA;
    private Company companyB;
    private String tokenA;
    private String tokenB;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        companyA = companyRepository.save(Company.builder()
                .name("Acme Corp")
                .domain("acme-cal-" + System.nanoTime() + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Global")
                .domain("beta-cal-" + System.nanoTime() + ".com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .verificationStatus("APPROVED")
                .build());

        recruiterA = userRepository.save(User.builder()
                .name("Alice Recruiter")
                .email("alice.recruiter." + System.nanoTime() + "@acme.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .timezone("America/New_York")
                .build());

        recruiterB = userRepository.save(User.builder()
                .name("Bob Recruiter")
                .email("bob.recruiter." + System.nanoTime() + "@beta.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .timezone("Asia/Kolkata")
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(recruiterA)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(recruiterB)
                .role(CompanyRole.RECRUITER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        tokenA = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(recruiterA)
        );

        tokenB = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(
                com.hyrrapp.modules.auth.security.UserPrincipal.create(recruiterB)
        );
    }

    @Test
    @DisplayName("Safety Rule: Verify PostgreSQL port 5432 is NEVER used")
    void testPostgresPort5432IsNeverUsed() {
        String datasourceUrl = environment.getProperty("spring.datasource.url");
        assertThat(datasourceUrl).isNotNull();
        assertThat(datasourceUrl).contains("h2:mem");
        assertThat(datasourceUrl).doesNotContain("5432");
        assertThat(datasourceUrl).doesNotContain("localhost:5432");
    }

    @Test
    @DisplayName("Phase B: CalendarConnection optimistic locking, encrypted tokens, and scalar getUserId()")
    void testCalendarConnectionOptimisticLockingAndTokenSecurity() {
        String rawAccessToken = "ya29.a0AfH6SMA-test-google-access-token-12345";
        String rawRefreshToken = "1//04test-refresh-token-67890";
        String encryptedAccess = tokenEncryptionService.encrypt(rawAccessToken);
        String encryptedRefresh = tokenEncryptionService.encrypt(rawRefreshToken);

        CalendarConnection connection = CalendarConnection.builder()
                .user(recruiterA)
                .provider(CalendarProvider.GOOGLE)
                .providerAccountId("alice@gmail.com")
                .status(CalendarConnectionStatus.CONNECTED)
                .accessToken(encryptedAccess)
                .refreshToken(encryptedRefresh)
                .tokenExpiresAt(LocalDateTime.now().plusHours(1))
                .syncEnabled(true)
                .selectedCalendarId("primary")
                .selectedCalendarName("Primary Calendar")
                .grantedScopes("https://www.googleapis.com/auth/calendar.events")
                .build();

        CalendarConnection saved = calendarConnectionRepository.save(connection);
        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getUserId()).isEqualTo(recruiterA.getId());
        assertThat(saved.getGrantedScopes()).isEqualTo("https://www.googleapis.com/auth/calendar.events");

        // Verify token decryption roundtrip
        String decryptedAccess = tokenEncryptionService.decrypt(saved.getAccessToken());
        String decryptedRefresh = tokenEncryptionService.decrypt(saved.getRefreshToken());
        assertThat(decryptedAccess).isEqualTo(rawAccessToken);
        assertThat(decryptedRefresh).isEqualTo(rawRefreshToken);

        // Verify versioning / optimistic locking initialization
        assertThat(saved.getVersion()).isNotNull();
    }

    @Test
    @DisplayName("Phase B: AvailabilitySlot creation, overlap queries, and optimistic locking")
    void testAvailabilitySlotCreationAndOverlapDetection() {
        LocalDateTime start1 = LocalDateTime.of(2026, 11, 10, 9, 0);
        LocalDateTime end1 = LocalDateTime.of(2026, 11, 10, 12, 0);

        AvailabilitySlot slot1 = AvailabilitySlot.builder()
                .user(recruiterA)
                .source(AvailabilitySource.WORKING_HOURS)
                .status(AvailabilityStatus.AVAILABLE)
                .startTime(start1)
                .endTime(end1)
                .timezone("America/New_York")
                .notes("Morning interviewing window")
                .build();

        AvailabilitySlot saved1 = availabilitySlotRepository.save(slot1);
        assertThat(saved1.getId()).isNotNull();
        assertThat(saved1.getUserId()).isEqualTo(recruiterA.getId());
        assertThat(saved1.getSource()).isEqualTo(AvailabilitySource.WORKING_HOURS);
        assertThat(saved1.getStatus()).isEqualTo(AvailabilityStatus.AVAILABLE);

        // Check overlap detection: overlapping interval [10:00 - 11:00]
        List<AvailabilitySlot> overlaps = availabilitySlotRepository.findOverlappingSlots(
                recruiterA.getId(),
                LocalDateTime.of(2026, 11, 10, 10, 0),
                LocalDateTime.of(2026, 11, 10, 11, 0)
        );
        assertThat(overlaps).hasSize(1);
        assertThat(overlaps.get(0).getId()).isEqualTo(saved1.getId());

        // Check non-overlapping interval [13:00 - 14:00]
        List<AvailabilitySlot> nonOverlaps = availabilitySlotRepository.findOverlappingSlots(
                recruiterA.getId(),
                LocalDateTime.of(2026, 11, 10, 13, 0),
                LocalDateTime.of(2026, 11, 10, 14, 0)
        );
        assertThat(nonOverlaps).isEmpty();
    }

    @Test
    @DisplayName("Phase C: Working hours overnight schedule validation and configuration")
    void testWorkingHoursOvernightScheduleValidation() {
        // 1. Regular day schedule: 09:00 - 17:00
        UpdateWorkingHoursRequest regularReq = UpdateWorkingHoursRequest.builder()
                .timezone("America/New_York")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.MONDAY)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(17, 0))
                                .isOvernight(false)
                                .isActive(true)
                                .build()
                ))
                .build();

        WorkingHoursDto regularDto = availabilityService.updateWorkingHours(null, regularReq, recruiterA.getEmail());
        assertThat(regularDto.getPeriods()).hasSize(1);
        assertThat(regularDto.getPeriods().get(0).getIsOvernight()).isFalse();

        // 2. Overnight schedule: 22:00 - 06:00 next day with isOvernight=true
        UpdateWorkingHoursRequest overnightReq = UpdateWorkingHoursRequest.builder()
                .timezone("America/New_York")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.TUESDAY)
                                .startTime(LocalTime.of(22, 0))
                                .endTime(LocalTime.of(6, 0))
                                .isOvernight(true)
                                .isActive(true)
                                .build()
                ))
                .build();

        WorkingHoursDto overnightDto = availabilityService.updateWorkingHours(null, overnightReq, recruiterA.getEmail());
        assertThat(overnightDto.getPeriods()).hasSize(1);
        assertThat(overnightDto.getPeriods().get(0).getStartTime()).isEqualTo(LocalTime.of(22, 0));
        assertThat(overnightDto.getPeriods().get(0).getEndTime()).isEqualTo(LocalTime.of(6, 0));
        assertThat(overnightDto.getPeriods().get(0).getIsOvernight()).isTrue();

        // 3. Invalid overnight where start == end
        UpdateWorkingHoursRequest invalidOvernight = UpdateWorkingHoursRequest.builder()
                .timezone("America/New_York")
                .periods(List.of(
                        UpdateWorkingHoursRequest.PeriodRequest.builder()
                                .dayOfWeek(DayOfWeek.WEDNESDAY)
                                .startTime(LocalTime.of(22, 0))
                                .endTime(LocalTime.of(22, 0))
                                .isOvernight(true)
                                .build()
                ))
                .build();

        assertThatThrownBy(() -> availabilityService.updateWorkingHours(null, invalidOvernight, recruiterA.getEmail()))
                .isInstanceOf(com.hyrrapp.common.exception.BadRequestException.class);
    }

    @Test
    @DisplayName("Phase C: Timezone conversion and daylight saving boundary consistency")
    void testTimezoneConversionAndDaylightSaving() {
        ZoneId nyZone = ZoneId.of("America/New_York");
        ZoneId kolkataZone = ZoneId.of("Asia/Kolkata");

        ZonedDateTime summerNy = ZonedDateTime.of(2026, 7, 15, 10, 0, 0, 0, nyZone);
        ZonedDateTime winterNy = ZonedDateTime.of(2026, 12, 15, 10, 0, 0, 0, nyZone);

        // Verify daylight saving offset transition in New York (-4 in summer vs -5 in winter)
        assertThat(summerNy.getOffset().getTotalSeconds()).isEqualTo(-14400); // UTC-4 (EDT)
        assertThat(winterNy.getOffset().getTotalSeconds()).isEqualTo(-18000); // UTC-5 (EST)

        // Convert New York summer 10:00 to Kolkata time (+5:30)
        ZonedDateTime kolkataSummer = summerNy.withZoneSameInstant(kolkataZone);
        assertThat(kolkataSummer.getHour()).isEqualTo(19);
        assertThat(kolkataSummer.getMinute()).isEqualTo(30);
    }

    @Test
    @DisplayName("Phase I: Cross-tenant and cross-user authorization enforcement")
    void testMultiTenantIsolationBlocked() throws Exception {
        // Recruiter B from Beta Global attempts to view Recruiter A's working hours in Acme Corp
        mockMvc.perform(get("/api/v1/availability/working-hours/" + recruiterA.getId())
                        .header("Authorization", tokenB))
                .andExpect(status().isUnauthorized());

        // Recruiter B attempts to modify Recruiter A's working hours
        UpdateWorkingHoursRequest hijackReq = UpdateWorkingHoursRequest.builder()
                .timezone("UTC")
                .periods(List.of())
                .build();

        mockMvc.perform(put("/api/v1/availability/working-hours/" + recruiterA.getId())
                        .header("Authorization", tokenB)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(hijackReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Phase D: Calendar provider registry and OAuth authorization URL generation")
    void testCalendarProviderRegistryAndOAuthUrlGeneration() {
        CalendarProviderService googleService = providerRegistry.getProvider(CalendarProvider.GOOGLE);
        assertThat(googleService).isNotNull();
        assertThat(googleService.getProviderType()).isEqualTo(CalendarProvider.GOOGLE);

        String authUrl = googleService.buildAuthorizationUrl("state-nonce-12345", "http://localhost:8080/api/v1/calendar/google/callback");
        assertThat(authUrl).contains("accounts.google.com");
        assertThat(authUrl).contains("state-nonce-12345");
        assertThat(authUrl).contains("scope=");

        CalendarProviderService msService = providerRegistry.getProvider(CalendarProvider.MICROSOFT);
        assertThat(msService).isNotNull();
        assertThat(msService.getProviderType()).isEqualTo(CalendarProvider.MICROSOFT);
    }

    @Test
    @DisplayName("Phase G: AvailabilitySlot REST API endpoints for creation, query, and deletion")
    void testAvailabilitySlotRestApiEndpoints() throws Exception {
        LocalDateTime start = LocalDateTime.of(2026, 11, 15, 14, 0);
        LocalDateTime end = LocalDateTime.of(2026, 11, 15, 16, 0);

        CreateAvailabilitySlotRequest createReq = CreateAvailabilitySlotRequest.builder()
                .startTime(start)
                .endTime(end)
                .source(AvailabilitySource.MANUAL_OVERRIDE)
                .status(AvailabilityStatus.AVAILABLE)
                .timezone("America/New_York")
                .notes("Interview panel available slot")
                .build();

        // 1. Create slot
        String responseJson = mockMvc.perform(post("/api/v1/availability/slots")
                        .header("Authorization", tokenA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.source").value("MANUAL_OVERRIDE"))
                .andExpect(jsonPath("$.data.status").value("AVAILABLE"))
                .andReturn().getResponse().getContentAsString();

        AvailabilitySlotDto created = objectMapper.readTree(responseJson).get("data")
                .traverse(objectMapper).readValueAs(AvailabilitySlotDto.class);
        assertThat(created.getId()).isNotNull();

        // 2. Query slots
        mockMvc.perform(get("/api/v1/availability/slots")
                        .header("Authorization", tokenA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(created.getId()));

        // 3. Delete slot
        mockMvc.perform(delete("/api/v1/availability/slots/" + created.getId())
                        .header("Authorization", tokenA))
                .andExpect(status().isOk());

        // 4. Verify slot is deleted
        assertThat(availabilitySlotRepository.findById(created.getId())).isEmpty();
    }
}
