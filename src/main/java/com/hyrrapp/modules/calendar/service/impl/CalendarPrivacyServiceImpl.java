package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarAnonymizeCandidateRequest;
import com.hyrrapp.modules.calendar.dto.CalendarAnonymizeResultDto;
import com.hyrrapp.modules.calendar.dto.CalendarPrivacySarExportDto;
import com.hyrrapp.modules.calendar.entity.*;
import com.hyrrapp.modules.calendar.repository.*;
import com.hyrrapp.modules.calendar.service.CalendarPrivacyService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.entity.Interview;
import com.hyrrapp.modules.interview.entity.InterviewStatus;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarPrivacyServiceImpl implements CalendarPrivacyService {

    private final CalendarParticipantRepository participantRepository;
    private final EventAttendanceRepository attendanceRepository;
    private final CalendarEventRepository eventRepository;
    private final InterviewRepository interviewRepository;
    private final CalendarPrivacyRequestRepository privacyRequestRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarSecurityAuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public CalendarPrivacySarExportDto exportSubjectDossier(String subjectEmail, Long companyId, String currentUserEmail) {
        if (subjectEmail == null || subjectEmail.isBlank()) {
            throw new BadRequestException("Subject email is required for Subject Access Request");
        }
        String cleanSubjectEmail = subjectEmail.trim().toLowerCase(Locale.ROOT);
        User actor = getUser(currentUserEmail);

        // Authorization check: User can export their own dossier, or recruiter/admin can export within their company
        boolean isSelf = actor.getEmail() != null && actor.getEmail().equalsIgnoreCase(cleanSubjectEmail);
        Long effectiveCompanyId = null;
        if (!isSelf) {
            effectiveCompanyId = validateAndResolveCompany(actor, companyId, false);
        } else if (companyId != null) {
            effectiveCompanyId = companyId;
        }

        String companyName = resolveCompanyName(effectiveCompanyId);

        // 1. Collect calendar participants
        List<CalendarParticipant> participants = participantRepository.findByEmailIgnoreCase(cleanSubjectEmail);

        // 2. Collect calendar events
        List<CalendarPrivacySarExportDto.SubjectCalendarEventEntry> eventEntries = new ArrayList<>();
        Set<Long> processedEventIds = new HashSet<>();

        for (CalendarParticipant p : participants) {
            CalendarEvent ev = p.getEvent();
            if (ev != null && !processedEventIds.contains(ev.getId())) {
                processedEventIds.add(ev.getId());
                eventEntries.add(CalendarPrivacySarExportDto.SubjectCalendarEventEntry.builder()
                        .eventId(ev.getId())
                        .title(ev.getTitle())
                        .startTime(ev.getStartTime())
                        .endTime(ev.getEndTime())
                        .timezone(ev.getTimezone())
                        .status(ev.getStatus() != null ? ev.getStatus().name() : null)
                        .role(p.getRole() != null ? p.getRole().name() : null)
                        .meetingProvider(ev.getMeetingProvider() != null ? ev.getMeetingProvider().name() : null)
                        .build());
            }
        }

        // 3. Collect attendance records
        List<EventAttendance> attendances = attendanceRepository.findByEmailIgnoreCase(cleanSubjectEmail);
        List<CalendarPrivacySarExportDto.SubjectAttendanceEntry> attEntries = attendances.stream()
                .map(a -> CalendarPrivacySarExportDto.SubjectAttendanceEntry.builder()
                        .attendanceId(a.getId())
                        .eventId(a.getEvent() != null ? a.getEvent().getId() : null)
                        .status(a.getStatus() != null ? a.getStatus().name() : null)
                        .checkInTime(a.getCheckInTime())
                        .checkOutTime(a.getCheckOutTime())
                        .notes(a.getNotes())
                        .recordedAt(a.getRecordedAt())
                        .build())
                .collect(Collectors.toList());

        // 4. Collect interviews if user exists
        Optional<User> subjectUser = userRepository.findByEmail(cleanSubjectEmail);
        List<Interview> interviews = subjectUser.isPresent()
                ? interviewRepository.findByApplicationUserIdAndStatusIn(
                        subjectUser.get().getId(),
                        List.of(InterviewStatus.SCHEDULED, InterviewStatus.COMPLETED, InterviewStatus.CANCELLED, InterviewStatus.RESCHEDULED))
                : List.of();

        List<CalendarPrivacySarExportDto.SubjectInterviewEntry> interviewEntries = interviews.stream()
                .map(i -> CalendarPrivacySarExportDto.SubjectInterviewEntry.builder()
                        .interviewId(i.getId())
                        .jobTitle(i.getApplication() != null ? i.getApplication().getJobTitle() : null)
                        .interviewRound(i.getRound() != null ? i.getRound().name() : null)
                        .scheduledAt(i.getScheduledAt())
                        .status(i.getStatus() != null ? i.getStatus().name() : null)
                        .build())
                .collect(Collectors.toList());

        // Record privacy request
        CalendarPrivacyRequest privReq = CalendarPrivacyRequest.builder()
                .requestType("SAR_EXPORT")
                .targetEmail(cleanSubjectEmail)
                .status("COMPLETED")
                .requestedBy(actor.getEmail())
                .company(effectiveCompanyId != null ? companyRepository.findById(effectiveCompanyId).orElse(null) : null)
                .recordsAffected(eventEntries.size() + attEntries.size() + interviewEntries.size())
                .notes(String.format("Subject Access Request export: %d events, %d attendances, %d interviews",
                        eventEntries.size(), attEntries.size(), interviewEntries.size()))
                .build();
        privacyRequestRepository.save(privReq);

        auditService.recordAuditEvent(
                actor.getEmail(),
                actor.getRole().name(),
                "PRIVACY_SAR_EXPORT",
                "CALENDAR_DOSSIER",
                cleanSubjectEmail,
                effectiveCompanyId,
                companyName,
                "ALLOWED",
                "MEDIUM",
                String.format("Exported calendar personal data dossier for %s. Records: %d",
                        cleanSubjectEmail, privReq.getRecordsAffected()),
                "recordsCount=" + privReq.getRecordsAffected(),
                null
        );

        return CalendarPrivacySarExportDto.builder()
                .subjectEmail(cleanSubjectEmail)
                .subjectName(participants.isEmpty() ? null : participants.get(0).getName())
                .companyId(effectiveCompanyId)
                .companyName(companyName)
                .exportedAt(LocalDateTime.now())
                .exportedBy(actor.getEmail())
                .totalEvents(eventEntries.size())
                .events(eventEntries)
                .totalAttendances(attEntries.size())
                .attendances(attEntries)
                .totalInterviews(interviewEntries.size())
                .interviews(interviewEntries)
                .complianceNotice("This data dossier is provided pursuant to GDPR Article 15 / CCPA Right to Access. Confidential internal interviewer notes and third-party references have been redacted to protect the privacy rights of other individuals.")
                .build();
    }

    @Override
    @Transactional
    public CalendarAnonymizeResultDto anonymizeCandidateData(CalendarAnonymizeCandidateRequest request, String currentUserEmail) {
        if (request == null || request.getCandidateEmail() == null || request.getCandidateEmail().isBlank()) {
            throw new BadRequestException("Candidate email is required for anonymization");
        }
        String cleanEmail = request.getCandidateEmail().trim().toLowerCase(Locale.ROOT);
        User actor = getUser(currentUserEmail);

        Long effectiveCompanyId = validateAndResolveCompany(actor, request.getCompanyId(), true);
        Company company = effectiveCompanyId != null ? companyRepository.findById(effectiveCompanyId).orElse(null) : null;

        String alias = generateAnonymizedAlias(cleanEmail);

        // 1. Anonymize participant records
        List<CalendarParticipant> participants = participantRepository.findByEmailIgnoreCase(cleanEmail);
        int pCount = 0;
        for (CalendarParticipant p : participants) {
            p.setName("[ANONYMIZED_CANDIDATE]");
            p.setEmail(alias);
            pCount++;
        }
        if (!participants.isEmpty()) {
            participantRepository.saveAll(participants);
        }

        // 2. Anonymize attendance records
        List<EventAttendance> attendances = attendanceRepository.findByEmailIgnoreCase(cleanEmail);
        int aCount = 0;
        for (EventAttendance a : attendances) {
            a.setName("[ANONYMIZED_ATTENDEE]");
            a.setEmail(alias);
            a.setNotes(null);
            a.setAbsenceReason(null);
            aCount++;
        }
        if (!attendances.isEmpty()) {
            attendanceRepository.saveAll(attendances);
        }

        int totalAffected = pCount + aCount;

        // Record privacy request
        CalendarPrivacyRequest privReq = CalendarPrivacyRequest.builder()
                .requestType("CANDIDATE_ANONYMIZATION")
                .targetEmail(alias) // Store only anonymized alias for target
                .status("COMPLETED")
                .requestedBy(actor.getEmail())
                .company(company)
                .recordsAffected(totalAffected)
                .notes(String.format("Right to Erasure / Candidate Anonymization: %d participants, %d attendances anonymized. Reason: %s",
                        pCount, aCount, request.getReason() != null ? request.getReason() : "Data Subject Request"))
                .build();
        CalendarPrivacyRequest savedReq = privacyRequestRepository.save(privReq);

        auditService.recordAuditEvent(
                actor.getEmail(),
                actor.getRole().name(),
                "CANDIDATE_ANONYMIZATION",
                "CALENDAR_PRIVACY",
                String.valueOf(savedReq.getId()),
                effectiveCompanyId,
                company != null ? company.getName() : null,
                "ALLOWED",
                "HIGH",
                String.format("Executed GDPR Right to Erasure / anonymization for candidate. Records affected: %d (participants: %d, attendances: %d). Anonymized alias: %s",
                        totalAffected, pCount, aCount, alias),
                "anonymizedCount=" + totalAffected,
                null
        );

        return CalendarAnonymizeResultDto.builder()
                .originalCandidateEmail(cleanEmail)
                .anonymizedAlias(alias)
                .participantsAnonymized(pCount)
                .attendancesAnonymized(aCount)
                .totalRecordsAffected(totalAffected)
                .privacyRequestId(savedReq.getId())
                .status("COMPLETED")
                .completedAt(LocalDateTime.now())
                .message("Candidate calendar data successfully anonymized across participants and attendance records.")
                .build();
    }

    private String generateAnonymizedAlias(String email) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            byte[] hash = sha.digest(email.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder("candidate_");
            for (int i = 0; i < 6; i++) {
                sb.append(String.format("%02x", hash[i]));
            }
            sb.append("@anonymized.local");
            return sb.toString();
        } catch (Exception ex) {
            return "candidate_anonymized_" + System.currentTimeMillis() + "@anonymized.local";
        }
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
    }

    private String resolveCompanyName(Long companyId) {
        if (companyId == null) return null;
        return companyRepository.findById(companyId).map(Company::getName).orElse(null);
    }

    private Long validateAndResolveCompany(User user, Long requestedCompanyId, boolean requireAdminRole) {
        if (user.getRole() == Role.SUPER_ADMIN || user.getRole() == Role.ADMIN) {
            return requestedCompanyId;
        }

        List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId());
        if (memberships.isEmpty()) {
            throw new AccessDeniedException("Access denied: You are not associated with any company");
        }

        Set<Long> memberCompanyIds = memberships.stream()
                .map(cm -> cm.getCompany().getId())
                .collect(Collectors.toSet());

        Long targetCompanyId = requestedCompanyId != null ? requestedCompanyId : memberships.get(0).getCompany().getId();

        if (!memberCompanyIds.contains(targetCompanyId)) {
            auditService.recordAccessDenied(
                    user.getEmail(),
                    user.getRole().name(),
                    "CROSS_TENANT_PRIVACY_ACCESS",
                    "COMPANY",
                    String.valueOf(targetCompanyId),
                    "Cross-tenant privacy request blocked: user not a member of target company"
            );
            throw new AccessDeniedException("Access denied: You do not have access to company ID " + targetCompanyId);
        }

        if (requireAdminRole) {
            CompanyMember member = memberships.stream()
                    .filter(cm -> cm.getCompany().getId().equals(targetCompanyId))
                    .findFirst()
                    .orElseThrow(() -> new AccessDeniedException("Access denied: Not a member of company"));

            CompanyRole r = member.getRole();
            if (r != CompanyRole.COMPANY_OWNER && r != CompanyRole.COMPANY_ADMIN) {
                auditService.recordAccessDenied(
                        user.getEmail(),
                        r.name(),
                        "UNAUTHORIZED_PRIVACY_ANONYMIZATION",
                        "COMPANY",
                        String.valueOf(targetCompanyId),
                        "User lacks company admin permissions for candidate anonymization"
                );
                throw new AccessDeniedException("Access denied: Company administrator permissions required to execute anonymization");
            }
        }

        return targetCompanyId;
    }
}
