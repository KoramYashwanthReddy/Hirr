package com.hyrrapp.modules.calendar.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.calendar.dto.CalendarRetentionCleanupResultDto;
import com.hyrrapp.modules.calendar.dto.CalendarSecuritySettingsDto;
import com.hyrrapp.modules.calendar.dto.ValidateUrlRequest;
import com.hyrrapp.modules.calendar.dto.ValidateUrlResponse;
import com.hyrrapp.modules.calendar.entity.CalendarEvent;
import com.hyrrapp.modules.calendar.entity.CalendarEventStatus;
import com.hyrrapp.modules.calendar.entity.CalendarPrivacyRequest;
import com.hyrrapp.modules.calendar.entity.CalendarSecuritySettings;
import com.hyrrapp.modules.calendar.repository.CalendarEventRepository;
import com.hyrrapp.modules.calendar.repository.CalendarPrivacyRequestRepository;
import com.hyrrapp.modules.calendar.repository.CalendarSecuritySettingsRepository;
import com.hyrrapp.modules.calendar.security.OutboundUrlSecurityValidator;
import com.hyrrapp.modules.calendar.service.CalendarSecurityAuditService;
import com.hyrrapp.modules.calendar.service.CalendarSecurityService;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CalendarSecurityServiceImpl implements CalendarSecurityService {

    private final CalendarSecuritySettingsRepository securitySettingsRepository;
    private final CalendarPrivacyRequestRepository privacyRequestRepository;
    private final CalendarEventRepository calendarEventRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final CalendarSecurityAuditService auditService;
    private final OutboundUrlSecurityValidator urlValidator;

    @Override
    @Transactional(readOnly = true)
    public CalendarSecuritySettingsDto getSecuritySettings(Long companyId, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, companyId, false);

        Company company = effectiveCompanyId != null
                ? companyRepository.findById(effectiveCompanyId).orElse(null)
                : null;

        CalendarSecuritySettings settings = effectiveCompanyId != null
                ? securitySettingsRepository.findByCompanyId(effectiveCompanyId).orElse(null)
                : null;

        if (settings == null) {
            return CalendarSecuritySettingsDto.builder()
                    .companyId(effectiveCompanyId)
                    .companyName(company != null ? company.getName() : "Global Platform Default")
                    .dataRetentionDays(365)
                    .anonymizeCandidateAfterDays(180)
                    .enforcePrivateMasking(true)
                    .restrictExternalSyncProviders(false)
                    .allowedMeetingProviders("GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM")
                    .requireWebhookSignatureVerification(true)
                    .auditLogRetentionDays(365)
                    .updatedAt(LocalDateTime.now())
                    .updatedBy("SYSTEM_DEFAULT")
                    .build();
        }

        return toDto(settings, company != null ? company.getName() : null);
    }

    @Override
    @Transactional
    public CalendarSecuritySettingsDto updateSecuritySettings(Long companyId, CalendarSecuritySettingsDto dto, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, companyId, true);

        Company company = effectiveCompanyId != null
                ? companyRepository.findById(effectiveCompanyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Company", "id", effectiveCompanyId))
                : null;

        CalendarSecuritySettings settings = effectiveCompanyId != null
                ? securitySettingsRepository.findByCompanyId(effectiveCompanyId)
                    .orElseGet(() -> CalendarSecuritySettings.builder().company(company).build())
                : securitySettingsRepository.findByCompanyId(null)
                    .orElseGet(() -> CalendarSecuritySettings.builder().build());

        settings.setDataRetentionDays(dto.getDataRetentionDays() != null ? dto.getDataRetentionDays() : 365);
        settings.setAnonymizeCandidateAfterDays(dto.getAnonymizeCandidateAfterDays() != null ? dto.getAnonymizeCandidateAfterDays() : 180);
        settings.setEnforcePrivateMasking(dto.getEnforcePrivateMasking() != null ? dto.getEnforcePrivateMasking() : true);
        settings.setRestrictExternalSyncProviders(dto.getRestrictExternalSyncProviders() != null ? dto.getRestrictExternalSyncProviders() : false);
        settings.setAllowedMeetingProviders(dto.getAllowedMeetingProviders() != null && !dto.getAllowedMeetingProviders().isBlank()
                ? dto.getAllowedMeetingProviders() : "GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM");
        settings.setRequireWebhookSignatureVerification(dto.getRequireWebhookSignatureVerification() != null ? dto.getRequireWebhookSignatureVerification() : true);
        settings.setAuditLogRetentionDays(dto.getAuditLogRetentionDays() != null ? dto.getAuditLogRetentionDays() : 365);
        settings.setUpdatedAt(LocalDateTime.now());
        settings.setUpdatedBy(user.getEmail());

        CalendarSecuritySettings saved = securitySettingsRepository.save(settings);

        auditService.recordAuditEvent(
                user.getEmail(),
                user.getRole().name(),
                "UPDATE_SECURITY_SETTINGS",
                "CALENDAR_SECURITY_SETTINGS",
                String.valueOf(saved.getId()),
                effectiveCompanyId,
                company != null ? company.getName() : "Global",
                "ALLOWED",
                "HIGH",
                String.format("Updated calendar security settings for company %s: retention=%dd, anonymize=%dd, masking=%b",
                        company != null ? company.getName() : "Global",
                        saved.getDataRetentionDays(),
                        saved.getAnonymizeCandidateAfterDays(),
                        saved.getEnforcePrivateMasking()),
                "dataRetentionDays=" + saved.getDataRetentionDays(),
                null
        );

        return toDto(saved, company != null ? company.getName() : null);
    }

    @Override
    @Transactional
    public CalendarRetentionCleanupResultDto runDataRetentionCleanup(Long companyId, String currentUserEmail) {
        User user = getUser(currentUserEmail);
        Long effectiveCompanyId = validateAndResolveCompany(user, companyId, true);
        Company company = effectiveCompanyId != null ? companyRepository.findById(effectiveCompanyId).orElse(null) : null;

        CalendarSecuritySettings settings = effectiveCompanyId != null
                ? securitySettingsRepository.findByCompanyId(effectiveCompanyId).orElse(null)
                : null;

        int retentionDays = settings != null && settings.getDataRetentionDays() != null
                ? settings.getDataRetentionDays() : 365;

        LocalDateTime cutoff = LocalDateTime.now().minusDays(retentionDays);

        // Find old events in company prior to cutoff
        List<CalendarEvent> oldEvents = effectiveCompanyId != null
                ? calendarEventRepository.findEventsByCompanyAndRange(effectiveCompanyId, LocalDateTime.of(2000, 1, 1, 0, 0), cutoff)
                : List.of();

        int purgedCount = 0;
        for (CalendarEvent event : oldEvents) {
            // Anonymize or close completed/cancelled events past retention
            if (event.getStatus() == CalendarEventStatus.COMPLETED || event.getStatus() == CalendarEventStatus.CANCELLED) {
                event.setDescription("[RETENTION_POLICY_REDACTED]");
                event.setMeetingInstructions(null);
                purgedCount++;
            }
        }
        if (!oldEvents.isEmpty()) {
            calendarEventRepository.saveAll(oldEvents);
        }

        // Record privacy request
        CalendarPrivacyRequest req = CalendarPrivacyRequest.builder()
                .requestType("RETENTION_PURGE")
                .targetEmail(company != null ? company.getName() : "COMPANY_" + effectiveCompanyId)
                .status("COMPLETED")
                .requestedBy(user.getEmail())
                .company(company)
                .recordsAffected(purgedCount)
                .notes(String.format("Executed data retention policy: evaluated %d events, redacted %d past cutoff %s",
                        oldEvents.size(), purgedCount, cutoff))
                .build();
        privacyRequestRepository.save(req);

        auditService.recordAuditEvent(
                user.getEmail(),
                user.getRole().name(),
                "DATA_RETENTION_CLEANUP",
                "CALENDAR_RETENTION",
                String.valueOf(effectiveCompanyId),
                effectiveCompanyId,
                company != null ? company.getName() : null,
                "ALLOWED",
                "MEDIUM",
                String.format("Executed calendar data retention cleanup. Threshold: %d days. Redacted: %d events.",
                        retentionDays, purgedCount),
                "redacted=" + purgedCount,
                null
        );

        return CalendarRetentionCleanupResultDto.builder()
                .companyId(effectiveCompanyId)
                .retentionDaysApplied(retentionDays)
                .eventsEvaluated(oldEvents.size())
                .recordsAnonymizedOrPurged(purgedCount)
                .auditLogsPurged(0)
                .completedAt(LocalDateTime.now())
                .status("COMPLETED")
                .summary(String.format("Retention cleanup applied successfully. %d events evaluated, %d records redacted.",
                        oldEvents.size(), purgedCount))
                .build();
    }

    @Override
    public ValidateUrlResponse validateUrl(ValidateUrlRequest request, String currentUserEmail) {
        if (request == null || request.getUrl() == null) {
            return ValidateUrlResponse.builder()
                    .url(null)
                    .safe(false)
                    .rejectionReason("Request or URL cannot be null")
                    .build();
        }
        ValidateUrlResponse resp = urlValidator.checkUrl(request.getUrl());
        if (!resp.isSafe()) {
            auditService.recordSecurityViolation(
                    currentUserEmail != null ? currentUserEmail : "ANONYMOUS",
                    "URL_SECURITY_CHECK_REJECTED",
                    "URL",
                    request.getUrl(),
                    resp.getRejectionReason()
            );
        }
        return resp;
    }

    private User getUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + email));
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
                    "ACCESS_COMPANY_SECURITY_SETTINGS",
                    "COMPANY",
                    String.valueOf(targetCompanyId),
                    "Cross-tenant access rejected: user does not belong to company"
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
                        "MODIFY_COMPANY_SECURITY_SETTINGS",
                        "COMPANY",
                        String.valueOf(targetCompanyId),
                        "User lacks company admin permissions"
                );
                throw new AccessDeniedException("Access denied: Company administrator permissions required");
            }
        }

        return targetCompanyId;
    }

    private CalendarSecuritySettingsDto toDto(CalendarSecuritySettings entity, String companyName) {
        return CalendarSecuritySettingsDto.builder()
                .companyId(entity.getCompany() != null ? entity.getCompany().getId() : null)
                .companyName(companyName)
                .dataRetentionDays(entity.getDataRetentionDays())
                .anonymizeCandidateAfterDays(entity.getAnonymizeCandidateAfterDays())
                .enforcePrivateMasking(entity.getEnforcePrivateMasking())
                .restrictExternalSyncProviders(entity.getRestrictExternalSyncProviders())
                .allowedMeetingProviders(entity.getAllowedMeetingProviders())
                .requireWebhookSignatureVerification(entity.getRequireWebhookSignatureVerification())
                .auditLogRetentionDays(entity.getAuditLogRetentionDays())
                .updatedAt(entity.getUpdatedAt())
                .updatedBy(entity.getUpdatedBy())
                .build();
    }
}
