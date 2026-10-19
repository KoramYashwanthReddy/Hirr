package com.hyrrapp.modules.calendar.service;

import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarPermissionRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarAuthorizationServiceTest {

    @Autowired
    private CalendarAuthorizationService calendarAuthorizationService;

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
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User alice;
    private User bob;
    private User admin;
    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(User.builder()
                .name("Alice Candidate")
                .firstName("Alice")
                .lastName("Candidate")
                .email("alice.auth@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.USER)
                .active(true)
                .enabled(true)
                .build());

        bob = userRepository.save(User.builder()
                .name("Bob Interviewer")
                .firstName("Bob")
                .lastName("Interviewer")
                .email("bob.auth@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.INTERVIEWER)
                .active(true)
                .enabled(true)
                .build());

        admin = userRepository.save(User.builder()
                .name("Platform Admin")
                .firstName("Super")
                .lastName("Admin")
                .email("admin.auth@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.ADMIN)
                .active(true)
                .enabled(true)
                .build());

        companyA = companyRepository.save(Company.builder()
                .name("Company Alpha")
                .domain("alpha.example.com")
                .status("ACTIVE")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Company Beta")
                .domain("beta.example.com")
                .status("ACTIVE")
                .build());
    }

    @Test
    @DisplayName("User A cannot view User B's personal calendar without explicit permission")
    void testPersonalCalendarPrivacy() {
        Calendar bobsCal = calendarRepository.save(Calendar.builder()
                .name("Bob's Personal Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(bob)
                .build());

        assertThat(calendarAuthorizationService.canViewCalendar(bobsCal, alice)).isFalse();
        assertThat(calendarAuthorizationService.canEditCalendar(bobsCal, alice)).isFalse();

        assertThatThrownBy(() -> calendarAuthorizationService.enforceViewCalendar(bobsCal, alice))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    @DisplayName("Admin user can view and manage system calendars, while personal calendars remain private")
    void testAdminCalendarAccess() {
        Calendar systemCal = calendarRepository.save(Calendar.builder()
                .name("HirrApp Global Holidays")
                .scope(CalendarScope.SYSTEM)
                .build());

        Calendar bobsCal = calendarRepository.save(Calendar.builder()
                .name("Bob's Private Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(bob)
                .build());

        // Admin can view and manage platform-level system calendars
        assertThat(calendarAuthorizationService.canViewCalendar(systemCal, admin)).isTrue();
        assertThat(calendarAuthorizationService.canEditCalendar(systemCal, admin)).isTrue();

        // Admin cannot automatically bypass Bob's private personal calendar without explicit permission
        assertThat(calendarAuthorizationService.canViewCalendar(bobsCal, admin)).isFalse();
    }

    @Test
    @DisplayName("Company member role-based organization calendar access")
    void testCompanyRoleAccess() {
        Calendar orgCalA = calendarRepository.save(Calendar.builder()
                .name("Alpha Hiring Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .build());

        // Bob is an INTERVIEWER in Company A
        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(bob)
                .role(CompanyRole.INTERVIEWER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        // Bob can view company A's calendar
        assertThat(calendarAuthorizationService.canViewCalendar(orgCalA, bob)).isTrue();
        // But Bob as interviewer cannot edit the calendar structure itself
        assertThat(calendarAuthorizationService.canEditCalendar(orgCalA, bob)).isFalse();

        // Alice is not in Company A, cannot view
        assertThat(calendarAuthorizationService.canViewCalendar(orgCalA, alice)).isFalse();
    }

    @Test
    @DisplayName("Company Owner can create and manage events on organization calendar")
    void testCompanyOwnerManageEvents() {
        User owner = userRepository.save(User.builder()
                .name("Company Owner")
                .firstName("Boss")
                .lastName("Man")
                .email("owner.alpha@example.com")
                .password(passwordEncoder.encode("Pass123"))
                .role(Role.COMPANY_OWNER)
                .active(true)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(owner)
                .role(CompanyRole.COMPANY_OWNER)
                .status(CompanyMemberStatus.ACTIVE)
                .build());

        Calendar orgCalA = calendarRepository.save(Calendar.builder()
                .name("Alpha Org Calendar")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .build());

        assertThat(calendarAuthorizationService.canCreateEvent(orgCalA, owner)).isTrue();
        assertThat(calendarAuthorizationService.canEditCalendar(orgCalA, owner)).isTrue();
    }

    @Test
    @DisplayName("Invited participant can view event even if they do not own the parent calendar")
    void testParticipantEventVisibility() {
        Calendar bobsCal = calendarRepository.save(Calendar.builder()
                .name("Bob's Team Calendar")
                .scope(CalendarScope.PERSONAL)
                .ownerUser(bob)
                .build());

        CalendarEvent event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(bobsCal)
                .title("Candidate Screening Interview")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(LocalDateTime.now().plusDays(2))
                .endTime(LocalDateTime.now().plusDays(2).plusMinutes(45))
                .createdBy(bob)
                .build());

        // Alice is invited as a participant
        calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(alice)
                .email(alice.getEmail())
                .name(alice.getName())
                .role(CalendarParticipantRole.CANDIDATE)
                .status(CalendarParticipantStatus.NEEDS_ACTION)
                .invitedAt(LocalDateTime.now())
                .build());

        // Alice can view the event!
        assertThat(calendarAuthorizationService.canViewEvent(event, alice)).isTrue();
    }
}
