package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.*;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.entity.Calendar;
import com.hyrrapp.modules.calendar.mapper.CalendarMapper;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarAuthorizationService;
import com.hyrrapp.modules.calendar.service.CalendarViewService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import jakarta.persistence.criteria.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * HIRRAPP CALENDAR — MODULE 19
 * Implementation of advanced calendar views, search, filtering, and team workload timeline.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CalendarViewServiceImpl implements CalendarViewService {

    private final CalendarRepository calendarRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final CalendarParticipantRepository calendarParticipantRepository;
    private final CalendarUserPreferenceRepository calendarUserPreferenceRepository;
    private final EventAttendanceRepository eventAttendanceRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final CalendarAuthorizationService authorizationService;

    @Override
    @Transactional(readOnly = true)
    public List<CalendarEventDto> getUnifiedEvents(CalendarEventFilterRequest filterRequest, String userEmail) {
        User user = findUserByEmail(userEmail);
        CalendarEventFilterRequest req = filterRequest != null ? filterRequest : new CalendarEventFilterRequest();

        validateDateRange(req.getStart(), req.getEnd());

        List<Long> calendarIds = getAccessibleCalendarIds(user);
        if (calendarIds.isEmpty()) {
            return Collections.emptyList();
        }

        Specification<CalendarEvent> spec = buildSpecification(calendarIds, req);
        Sort sort = Sort.by("startTime").ascending();
        List<CalendarEvent> events = calendarEventRepository.findAll(spec, sort);

        return events.stream()
                .map(event -> toDtoWithAccessMasking(event, user))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CalendarEventDto> searchEvents(
            String query,
            CalendarEventFilterRequest filterRequest,
            Pageable pageable,
            String userEmail
    ) {
        User user = findUserByEmail(userEmail);
        CalendarEventFilterRequest req = filterRequest != null ? filterRequest : new CalendarEventFilterRequest();
        if (query != null && !query.isBlank()) {
            req.setSearch(query.trim());
        }

        validateDateRange(req.getStart(), req.getEnd());

        List<Long> calendarIds = getAccessibleCalendarIds(user);
        if (calendarIds.isEmpty()) {
            return PageResponse.of(Page.empty(pageable));
        }

        Specification<CalendarEvent> spec = buildSpecification(calendarIds, req);
        Pageable effectivePageable = ensureSort(pageable);
        Page<CalendarEvent> page = calendarEventRepository.findAll(spec, effectivePageable);

        return PageResponse.of(page, event -> toDtoWithAccessMasking(event, user));
    }

    @Override
    @Transactional(readOnly = true)
    public TeamWorkloadResponse getTeamWorkload(
            LocalDateTime start,
            LocalDateTime end,
            Long companyId,
            String userEmail
    ) {
        User user = findUserByEmail(userEmail);
        boolean isPlatformStaff = user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN;
        boolean hasActiveCompanyRole = !isPlatformStaff && companyMemberRepository.findByUserId(user.getId()).stream()
                .anyMatch(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
        if (user.getRole() == Role.USER && !hasActiveCompanyRole) {
            throw new org.springframework.security.access.AccessDeniedException("Candidates are not permitted to view team interview workload schedule matrix");
        }

        LocalDateTime effectiveStart = start != null ? start : LocalDateTime.now().with(LocalTime.MIN);
        LocalDateTime effectiveEnd = end != null ? end : effectiveStart.plusDays(7).with(LocalTime.MAX);
        validateDateRange(effectiveStart, effectiveEnd);

        // Authorization check: User must be authorized for company team views
        Company company = resolveAndAuthorizeCompany(user, companyId);

        List<CompanyMember> members = companyMemberRepository.findByCompanyId(company.getId());
        List<Calendar> companyCalendars = calendarRepository.findByCompanyId(company.getId());
        List<Long> calendarIds = companyCalendars.stream().map(Calendar::getId).collect(Collectors.toList());

        List<CalendarEvent> allEvents = calendarIds.isEmpty() ? Collections.emptyList()
                : calendarEventRepository.findEventsInRangeForCalendars(calendarIds, effectiveStart, effectiveEnd);

        List<InterviewerWorkloadDto> workloadList = new ArrayList<>();
        int totalTeamInterviews = 0;

        for (CompanyMember member : members) {
            User memberUser = member.getUser();
            if (memberUser == null) continue;

            // Find events for this member
            List<CalendarEvent> memberEvents = allEvents.stream()
                    .filter(e -> e.getStatus() != CalendarEventStatus.CANCELLED)
                    .filter(e -> isUserAssignedToEvent(e, memberUser))
                    .sorted(Comparator.comparing(CalendarEvent::getStartTime))
                    .collect(Collectors.toList());

            int interviewCount = (int) memberEvents.stream()
                    .filter(e -> e.getEventType() == CalendarEventType.INTERVIEW || e.getEventType() == CalendarEventType.SCREENING)
                    .count();
            totalTeamInterviews += interviewCount;

            int totalMinutes = memberEvents.stream()
                    .mapToInt(e -> (int) Duration.between(e.getStartTime(), e.getEndTime()).toMinutes())
                    .sum();

            // Detect overlapping events for this member
            List<Long> conflictEventIds = detectConflictEventIds(memberEvents);

            // Fetch user preference working hours or defaults
            LocalTime hoursStart = LocalTime.of(9, 0);
            LocalTime hoursEnd = LocalTime.of(17, 0);
            var prefOpt = calendarUserPreferenceRepository.findByUserId(memberUser.getId());
            if (prefOpt.isPresent()) {
                CalendarUserPreference pref = prefOpt.get();
                if (pref.getWorkingHoursStart() != null) hoursStart = pref.getWorkingHoursStart();
                if (pref.getWorkingHoursEnd() != null) hoursEnd = pref.getWorkingHoursEnd();
            }

            List<CalendarEventDto> eventDtos = memberEvents.stream()
                    .map(e -> toDtoWithAccessMasking(e, user))
                    .collect(Collectors.toList());

            workloadList.add(InterviewerWorkloadDto.builder()
                    .userId(memberUser.getId())
                    .name(memberUser.getName())
                    .email(memberUser.getEmail())
                    .role(member.getRole() != null ? member.getRole().name() : "MEMBER")
                    .companyId(company.getId())
                    .totalInterviewsCount(interviewCount)
                    .totalMinutesScheduled(totalMinutes)
                    .workingHoursStart(hoursStart)
                    .workingHoursEnd(hoursEnd)
                    .hasConflicts(!conflictEventIds.isEmpty())
                    .conflictEventIds(conflictEventIds)
                    .events(eventDtos)
                    .build());
        }

        int totalMinutesAll = workloadList.stream().mapToInt(InterviewerWorkloadDto::getTotalMinutesScheduled).sum();
        int totalConflicts = (int) workloadList.stream().filter(InterviewerWorkloadDto::isHasConflicts).count();

        return TeamWorkloadResponse.builder()
                .companyId(company.getId())
                .companyName(company.getName())
                .start(effectiveStart)
                .end(effectiveEnd)
                .totalTeamInterviews(totalTeamInterviews)
                .totalInterviewsScheduled(totalTeamInterviews)
                .totalInterviewMinutes(totalMinutesAll)
                .totalInterviewers(workloadList.size())
                .conflictCount(totalConflicts)
                .interviewers(workloadList)
                .build();
    }

    private Company resolveAndAuthorizeCompany(User user, Long companyId) {
        if (companyId != null) {
            Company company = companyRepository.findById(companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company", "id", companyId));

            if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
                return company;
            }

            boolean isMember = companyMemberRepository.existsByCompanyIdAndUserId(companyId, user.getId());
            if (!isMember) {
                log.warn("[SECURITY_DENIED] User {} attempted unauthorized access to company ID {} workload", user.getEmail(), companyId);
                throw new org.springframework.security.access.AccessDeniedException("User is not a member of company: " + companyId);
            }
            return company;
        } else {
            if (user.getRole() == Role.SUPER_ADMIN) {
                // If superadmin without companyId, take first company or throw
                return companyRepository.findAll().stream().findFirst()
                        .orElseThrow(() -> new BadRequestException("No company exists on the platform"));
            }

            List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
            if (memberships.isEmpty()) {
                throw new UnauthorizedException("Access denied: You do not belong to any company");
            }
            return memberships.get(0).getCompany();
        }
    }

    private boolean isUserAssignedToEvent(CalendarEvent event, User memberUser) {
        if (event == null || memberUser == null) return false;
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(memberUser.getId())) {
            return true;
        }
        if (event.getInterview() != null && event.getInterview().getInterviewer() != null
                && event.getInterview().getInterviewer().getId().equals(memberUser.getId())) {
            return true;
        }
        return calendarParticipantRepository.findByEventIdAndUserId(event.getId(), memberUser.getId()).isPresent();
    }

    private List<Long> detectConflictEventIds(List<CalendarEvent> sortedEvents) {
        Set<Long> conflictIds = new HashSet<>();
        for (int i = 0; i < sortedEvents.size(); i++) {
            CalendarEvent e1 = sortedEvents.get(i);
            for (int j = i + 1; j < sortedEvents.size(); j++) {
                CalendarEvent e2 = sortedEvents.get(j);
                if (e2.getStartTime().isBefore(e1.getEndTime())) {
                    conflictIds.add(e1.getId());
                    conflictIds.add(e2.getId());
                } else {
                    break;
                }
            }
        }
        return new ArrayList<>(conflictIds);
    }

    private Specification<CalendarEvent> buildSpecification(
            List<Long> calendarIds,
            CalendarEventFilterRequest req
    ) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            predicates.add(root.get("calendar").get("id").in(calendarIds));

            if (req.getCompanyId() != null) {
                predicates.add(cb.equal(root.get("calendar").get("company").get("id"), req.getCompanyId()));
            }

            if (req.getStart() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("endTime"), req.getStart()));
            }

            if (req.getEnd() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startTime"), req.getEnd()));
            }

            if (req.getType() != null) {
                predicates.add(cb.equal(root.get("eventType"), req.getType()));
            }

            if (req.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), req.getStatus()));
            } else if (!Boolean.TRUE.equals(req.getShowDeclined())) {
                predicates.add(cb.notEqual(root.get("status"), CalendarEventStatus.CANCELLED));
            }

            if (req.getInterviewRound() != null) {
                predicates.add(cb.equal(root.get("interview").get("round"), req.getInterviewRound()));
            }

            if (req.getParticipantUserId() != null) {
                Join<CalendarEvent, CalendarParticipant> partJoin = root.join("participants", JoinType.LEFT);
                predicates.add(cb.equal(partJoin.get("user").get("id"), req.getParticipantUserId()));
            }

            if (req.getMeetingMode() != null) {
                predicates.add(cb.equal(root.get("meetingMode"), req.getMeetingMode()));
            }

            if (req.getSearch() != null && !req.getSearch().trim().isEmpty()) {
                String term = "%" + req.getSearch().trim().toLowerCase() + "%";
                Predicate titleLike = cb.like(cb.lower(root.get("title")), term);
                Predicate descLike = cb.like(cb.lower(cb.coalesce(root.get("description"), "")), term);
                Predicate locLike = cb.like(cb.lower(cb.coalesce(root.get("location"), "")), term);
                predicates.add(cb.or(titleLike, descLike, locLike));
            }

            if (query != null) {
                query.distinct(true);
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private List<Long> getAccessibleCalendarIds(User user) {
        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        List<Long> companyIds = memberships.stream()
                .map(m -> m.getCompany().getId())
                .collect(Collectors.toList());
        if (companyIds.isEmpty()) {
            companyIds = Collections.singletonList(-1L);
        }
        return calendarRepository.findAccessibleCalendars(user.getId(), companyIds).stream()
                .map(Calendar::getId)
                .collect(Collectors.toList());
    }

    private CalendarEventDto toDtoWithAccessMasking(CalendarEvent event, User user) {
        CalendarAccessLevel level = authorizationService.resolveCalendarAccessLevel(event.getCalendar(), user);
        CalendarEventDto dto = CalendarMapper.toEventDto(event);

        if (level == CalendarAccessLevel.FREE_BUSY_ONLY && !isDirectlyInvolved(event, user)) {
            dto.setTitle("Busy");
            dto.setDescription(null);
            dto.setLocation(null);
            dto.setMeetingLink(null);
            dto.setConferenceId(null);
            dto.setDialInNumber(null);
            dto.setDialInPin(null);
            dto.setMeetingInstructions(null);
            dto.setParticipants(Collections.emptyList());
            dto.setCandidateName(null);
            dto.setCandidateEmail(null);
            dto.setApplicationId(null);
            dto.setJobTitle(null);
            dto.setCompanyName(null);
        } else if (dto.getParticipants() != null && !dto.getParticipants().isEmpty() && event.getId() != null) {
            List<EventAttendance> attendances = eventAttendanceRepository.findByEventIdOrderByEmailAsc(event.getId());
            Map<Long, AttendanceStatus> partAttendanceMap = attendances.stream()
                    .filter(a -> a.getParticipant() != null && a.getParticipant().getId() != null)
                    .collect(Collectors.toMap(a -> a.getParticipant().getId(), EventAttendance::getStatus, (s1, s2) -> s1));

            for (CalendarParticipantDto pDto : dto.getParticipants()) {
                if (pDto.getId() != null && partAttendanceMap.containsKey(pDto.getId())) {
                    pDto.setAttendanceStatus(partAttendanceMap.get(pDto.getId()));
                } else {
                    pDto.setAttendanceStatus(AttendanceStatus.PENDING);
                }
            }
        }
        return dto;
    }

    private boolean isDirectlyInvolved(CalendarEvent event, User user) {
        if (event == null || user == null) return false;
        if (event.getCreatedBy() != null && event.getCreatedBy().getId().equals(user.getId())) {
            return true;
        }
        if (calendarParticipantRepository.findByEventIdAndUserId(event.getId(), user.getId()).isPresent()) {
            return true;
        }
        if (user.getEmail() != null && calendarParticipantRepository.findByEventIdAndEmail(event.getId(), user.getEmail().toLowerCase()).isPresent()) {
            return true;
        }
        if (event.getInterview() != null) {
            if (event.getInterview().getApplication() != null &&
                    event.getInterview().getApplication().getUser() != null &&
                    event.getInterview().getApplication().getUser().getId().equals(user.getId())) {
                return true;
            }
            if (event.getInterview().getInterviewer() != null &&
                    event.getInterview().getInterviewer().getId().equals(user.getId())) {
                return true;
            }
        }
        return false;
    }

    private void validateDateRange(LocalDateTime start, LocalDateTime end) {
        if (start != null && end != null && end.isBefore(start)) {
            throw new BadRequestException("Filter end time cannot be before start time");
        }
    }

    private Pageable ensureSort(Pageable pageable) {
        if (pageable.getSort().isSorted()) {
            return pageable;
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by("startTime").ascending());
    }

    private User findUserByEmail(String email) {
        String normalized = email != null ? email.trim().toLowerCase() : "";
        return userRepository.findByEmail(normalized)
                .orElseThrow(() -> new ResourceNotFoundException("User", "email", normalized));
    }
}
