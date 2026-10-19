package com.hyrrapp.modules.calendar.repository;

import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarPersistenceTest {

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private CalendarPermissionRepository calendarPermissionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User testUser;
    private Company testCompany;

    @BeforeEach
    void setUp() {
        testUser = userRepository.save(User.builder()
                .name("Calendar Test User")
                .firstName("Calendar")
                .lastName("Tester")
                .email("cal.tester@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        testCompany = companyRepository.save(Company.builder()
                .name("Acme Corporation")
                .domain("acme.example.com")
                .industry("Technology")
                .status("ACTIVE")
                .build());
    }

    @Test
    @DisplayName("Should persist and retrieve PERSONAL calendar with defaults")
    void testPersistPersonalCalendar() {
        Calendar personalCal = Calendar.builder()
                .name("My Personal Schedule")
                .description("Personal reminders and availability")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(testUser)
                .timezone("Asia/Kolkata")
                .color("#4F46E5")
                .isPrimary(true)
                .isActive(true)
                .build();

        Calendar saved = calendarRepository.save(personalCal);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCreatedAt()).isNotNull();
        assertThat(saved.getUpdatedAt()).isNotNull();
        assertThat(saved.getVersion()).isNotNull();

        Optional<Calendar> retrieved = calendarRepository.findById(saved.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getScope()).isEqualTo(CalendarScope.PERSONAL);
        assertThat(retrieved.get().getOwnerUser().getId()).isEqualTo(testUser.getId());
        assertThat(retrieved.get().isPrimary()).isTrue();
    }

    @Test
    @DisplayName("Should persist and retrieve ORGANIZATION calendar linked to company")
    void testPersistOrganizationCalendar() {
        Calendar orgCal = Calendar.builder()
                .name("Engineering Recruitment")
                .description("Company-wide interviews and panel rounds")
                .scope(CalendarScope.ORGANIZATION)
                .company(testCompany)
                .timezone("UTC")
                .isPrimary(false)
                .isActive(true)
                .build();

        Calendar saved = calendarRepository.save(orgCal);

        assertThat(saved.getId()).isNotNull();
        assertThat(saved.getCompany().getId()).isEqualTo(testCompany.getId());

        List<Calendar> companyCalendars = calendarRepository.findByCompanyId(testCompany.getId());
        assertThat(companyCalendars).isNotEmpty();
        assertThat(companyCalendars.get(0).getName()).isEqualTo("Engineering Recruitment");
    }

    @Test
    @DisplayName("Should persist CalendarEvent with participants and cascade properly")
    void testPersistEventWithParticipants() {
        Calendar cal = calendarRepository.save(Calendar.builder()
                .name("Test Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(testUser)
                .build());

        LocalDateTime start = LocalDateTime.now().plusDays(1);
        LocalDateTime end = start.plusHours(1);

        CalendarEvent event = CalendarEvent.builder()
                .calendar(cal)
                .title("System Design Architectural Sync")
                .description("Reviewing distributed messaging pipeline")
                .eventType(CalendarEventType.MEETING)
                .startTime(start)
                .endTime(end)
                .createdBy(testUser)
                .status(CalendarEventStatus.SCHEDULED)
                .location("Virtual Room B")
                .meetingLink("https://meet.hyrrapp.com/sync-123")
                .build();

        CalendarEvent savedEvent = calendarEventRepository.save(event);
        assertThat(savedEvent.getId()).isNotNull();

        CalendarParticipant participant = CalendarParticipant.builder()
                .event(savedEvent)
                .user(testUser)
                .email(testUser.getEmail())
                .name(testUser.getName())
                .role(CalendarParticipantRole.ORGANIZER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .invitedAt(LocalDateTime.now())
                .build();

        CalendarParticipant savedPart = calendarParticipantRepository.save(participant);
        assertThat(savedPart.getId()).isNotNull();

        List<CalendarParticipant> parts = calendarParticipantRepository.findByEventId(savedEvent.getId());
        assertThat(parts).hasSize(1);
        assertThat(parts.get(0).getEmail()).isEqualTo(testUser.getEmail());
        assertThat(parts.get(0).getStatus()).isEqualTo(CalendarParticipantStatus.ACCEPTED);
    }

    @Test
    @DisplayName("Should persist CalendarPermission for ACL sharing")
    void testPersistCalendarPermission() {
        Calendar cal = calendarRepository.save(Calendar.builder()
                .name("Shared Calendar")
                .scope(CalendarScope.SHARED)
                .ownerUser(testUser)
                .build());

        User colleague = userRepository.save(User.builder()
                .name("Colleague")
                .firstName("Jane")
                .lastName("Colleague")
                .email("jane.colleague@example.com")
                .password(passwordEncoder.encode("Password123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        CalendarPermission permission = CalendarPermission.builder()
                .calendar(cal)
                .granteeUser(colleague)
                .permissionLevel(CalendarAccessLevel.READ_WRITE)
                .grantedBy(testUser)
                .build();

        CalendarPermission savedPerm = calendarPermissionRepository.save(permission);
        assertThat(savedPerm.getId()).isNotNull();

        Optional<CalendarPermission> retrieved = calendarPermissionRepository.findByCalendarIdAndGranteeUserId(cal.getId(), colleague.getId());
        assertThat(retrieved).isPresent();
        assertThat(retrieved.get().getPermissionLevel()).isEqualTo(CalendarAccessLevel.READ_WRITE);
    }
}
