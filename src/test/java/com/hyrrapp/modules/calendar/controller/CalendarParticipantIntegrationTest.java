package com.hyrrapp.modules.calendar.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.calendar.dto.CalendarParticipantRequest;
import com.hyrrapp.modules.calendar.dto.EventRsvpRequest;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarParticipantRepository;
import com.hyrrapp.modules.calendar.repository.CalendarRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class CalendarParticipantIntegrationTest {

    private MockMvc mockMvc;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private CompanyRepository companyRepository;

    @Autowired
    private CompanyMemberRepository companyMemberRepository;

    @Autowired
    private CalendarRepository calendarRepository;

    @Autowired
    private CalendarEventRepository calendarEventRepository;

    @Autowired
    private CalendarParticipantRepository calendarParticipantRepository;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private ObjectMapper objectMapper;

    private Company companyA;
    private Company companyB;
    private User organizerUser;
    private User candidateUser;
    private User colleagueUser;
    private User externalCompanyUser;
    private Calendar companyCalendar;
    private CalendarEvent event;
    private CalendarParticipant organizerPart;
    private CalendarParticipant candidatePart;
    private String organizerToken;
    private String candidateToken;
    private String externalUserToken;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(SecurityMockMvcConfigurers.springSecurity())
                .build();

        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        companyA = companyRepository.save(Company.builder()
                .name("Alpha Tech Inc")
                .domain("alphatech.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        companyB = companyRepository.save(Company.builder()
                .name("Beta Solutions")
                .domain("betasolutions.com")
                .status("ACTIVE")
                .verification("VERIFIED")
                .build());

        organizerUser = userRepository.save(User.builder()
                .name("Sarah Organizer")
                .email("sarah.organizer@alphatech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(organizerUser)
                .role(CompanyRole.RECRUITER)
                .build());

        colleagueUser = userRepository.save(User.builder()
                .name("David Colleague")
                .email("david.colleague@alphatech.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.INTERVIEWER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyA)
                .user(colleagueUser)
                .role(CompanyRole.INTERVIEWER)
                .build());

        candidateUser = userRepository.save(User.builder()
                .name("Charlie Candidate")
                .email("charlie.cand@example.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.USER)
                .enabled(true)
                .build());

        externalCompanyUser = userRepository.save(User.builder()
                .name("Eve External")
                .email("eve.external@betasolutions.com")
                .password(passwordEncoder.encode("Password123!"))
                .role(Role.RECRUITER)
                .enabled(true)
                .build());

        companyMemberRepository.save(CompanyMember.builder()
                .company(companyB)
                .user(externalCompanyUser)
                .role(CompanyRole.RECRUITER)
                .build());

        companyCalendar = calendarRepository.save(Calendar.builder()
                .name("Alpha Tech Engineering Hiring")
                .scope(CalendarScope.ORGANIZATION)
                .company(companyA)
                .ownerUser(organizerUser)
                .isPrimary(true)
                .isActive(true)
                .build());

        LocalDateTime now = LocalDateTime.now().plusDays(2).withHour(10).withMinute(0).withSecond(0).withNano(0);
        event = calendarEventRepository.save(CalendarEvent.builder()
                .calendar(companyCalendar)
                .title("System Architecture Interview")
                .description("Deep dive into distributed systems")
                .eventType(CalendarEventType.INTERVIEW)
                .startTime(now)
                .endTime(now.plusHours(1))
                .status(CalendarEventStatus.SCHEDULED)
                .createdBy(organizerUser)
                .build());

        organizerPart = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(organizerUser)
                .email(organizerUser.getEmail())
                .name(organizerUser.getName())
                .role(CalendarParticipantRole.ORGANIZER)
                .status(CalendarParticipantStatus.ACCEPTED)
                .invitedAt(LocalDateTime.now())
                .build());

        candidatePart = calendarParticipantRepository.save(CalendarParticipant.builder()
                .event(event)
                .user(candidateUser)
                .email(candidateUser.getEmail())
                .name(candidateUser.getName())
                .role(CalendarParticipantRole.CANDIDATE)
                .status(CalendarParticipantStatus.NEEDS_ACTION)
                .invitedAt(LocalDateTime.now())
                .build());

        event.getParticipants().add(organizerPart);
        event.getParticipants().add(candidatePart);
        calendarEventRepository.save(event);

        organizerToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(organizerUser));
        candidateToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(candidateUser));
        externalUserToken = "Bearer " + jwtTokenProvider.generateTokenFromUserDetails(UserPrincipal.create(externalCompanyUser));
    }

    @Test
    @DisplayName("Module 08: Adding participant successfully persists participant with NEEDS_ACTION status")
    void testAddParticipant_success() throws Exception {
        CalendarParticipantRequest req = CalendarParticipantRequest.builder()
                .email(colleagueUser.getEmail())
                .name(colleagueUser.getName())
                .role(CalendarParticipantRole.INTERVIEWER)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/participants")
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value(colleagueUser.getEmail()))
                .andExpect(jsonPath("$.data.role").value("INTERVIEWER"))
                .andExpect(jsonPath("$.data.status").value("NEEDS_ACTION"));

        List<CalendarParticipant> parts = calendarParticipantRepository.findByEventId(event.getId());
        assertThat(parts).anyMatch(p -> p.getEmail().equalsIgnoreCase(colleagueUser.getEmail()));
    }

    @Test
    @DisplayName("Module 08: Duplicate participant invitation is rejected with Bad Request")
    void testAddParticipant_duplicateEmailRejected() throws Exception {
        CalendarParticipantRequest req = CalendarParticipantRequest.builder()
                .email(candidateUser.getEmail())
                .role(CalendarParticipantRole.ATTENDEE)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/participants")
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Module 08: Cross-company user cannot be added as company interviewer")
    void testAddParticipant_crossCompanyInterviewerRejected() throws Exception {
        CalendarParticipantRequest req = CalendarParticipantRequest.builder()
                .email(externalCompanyUser.getEmail())
                .role(CalendarParticipantRole.INTERVIEWER)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/participants")
                        .header("Authorization", organizerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Module 08: Non-organizer unauthorized user cannot add participants")
    void testAddParticipant_unauthorizedUserRejected() throws Exception {
        CalendarParticipantRequest req = CalendarParticipantRequest.builder()
                .email("someone.else@example.com")
                .role(CalendarParticipantRole.ATTENDEE)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/participants")
                        .header("Authorization", externalUserToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Module 08: Listing event participants returns all active invitations")
    void testGetParticipants_listsAllInvitedParticipants() throws Exception {
        mockMvc.perform(get("/api/v1/calendar-events/" + event.getId() + "/participants")
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    @Test
    @DisplayName("Module 08: Participant summary calculates accurate response status distribution")
    void testGetParticipantSummary_returnsAccurateCounts() throws Exception {
        mockMvc.perform(get("/api/v1/calendar-events/" + event.getId() + "/participants/summary")
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.acceptedCount").value(1))
                .andExpect(jsonPath("$.data.needsActionCount").value(1))
                .andExpect(jsonPath("$.data.declinedCount").value(0))
                .andExpect(jsonPath("$.data.tentativeCount").value(0));
    }

    @Test
    @DisplayName("Module 08: Participant can accept an invitation (RSVP ACCEPTED)")
    void testRsvpEvent_accept() throws Exception {
        EventRsvpRequest rsvp = EventRsvpRequest.builder()
                .status(CalendarParticipantStatus.ACCEPTED)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/rsvp")
                        .header("Authorization", candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rsvp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.data.respondedAt").isNotEmpty());

        CalendarParticipant updated = calendarParticipantRepository.findById(candidatePart.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarParticipantStatus.ACCEPTED);
        assertThat(updated.getRespondedAt()).isNotNull();
    }

    @Test
    @DisplayName("Module 08: Participant can mark an invitation as TENTATIVE")
    void testRsvpEvent_tentative() throws Exception {
        EventRsvpRequest rsvp = EventRsvpRequest.builder()
                .status(CalendarParticipantStatus.TENTATIVE)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/rsvp")
                        .header("Authorization", candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rsvp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("TENTATIVE"));

        CalendarParticipant updated = calendarParticipantRepository.findById(candidatePart.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarParticipantStatus.TENTATIVE);
    }

    @Test
    @DisplayName("Module 08: Participant can decline an invitation (RSVP DECLINED) preserving history")
    void testRsvpEvent_decline() throws Exception {
        EventRsvpRequest rsvp = EventRsvpRequest.builder()
                .status(CalendarParticipantStatus.DECLINED)
                .build();

        mockMvc.perform(post("/api/v1/calendar-events/" + event.getId() + "/rsvp")
                        .header("Authorization", candidateToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(rsvp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("DECLINED"));

        CalendarParticipant updated = calendarParticipantRepository.findById(candidatePart.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(CalendarParticipantStatus.DECLINED);
        // Record must not be deleted
        assertThat(calendarParticipantRepository.existsById(candidatePart.getId())).isTrue();
    }

    @Test
    @DisplayName("Module 08: Organizer can remove a participant from the event")
    void testRemoveParticipant_success() throws Exception {
        mockMvc.perform(delete("/api/v1/calendar-events/" + event.getId() + "/participants/" + candidatePart.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        assertThat(calendarParticipantRepository.existsById(candidatePart.getId())).isFalse();
    }

    @Test
    @DisplayName("Module 08: Organizer cannot remove the sole organizer from the event")
    void testRemoveParticipant_cannotRemoveSoleOrganizer() throws Exception {
        mockMvc.perform(delete("/api/v1/calendar-events/" + event.getId() + "/participants/" + organizerPart.getId())
                        .header("Authorization", organizerToken))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    @DisplayName("Module 08: Unauthorized user cannot remove participants")
    void testRemoveParticipant_unauthorizedUserRejected() throws Exception {
        mockMvc.perform(delete("/api/v1/calendar-events/" + event.getId() + "/participants/" + candidatePart.getId())
                        .header("Authorization", externalUserToken))
                .andExpect(status().isUnauthorized());
    }
}
