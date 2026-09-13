package com.hyrrapp.modules.company.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.CompanyActivityLogResponse;
import com.hyrrapp.modules.company.entity.CompanyActivityLog;
import com.hyrrapp.modules.company.repository.CompanyActivityLogRepository;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyActivityLogService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class CompanyActivityLogServiceImpl implements CompanyActivityLogService {

    private final CompanyActivityLogRepository activityLogRepository;
    private final CompanyRepository companyRepository;
    private final CompanyMemberRepository memberRepository;

    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy HH:mm");

    @Override
    @Transactional
    public void logActivity(Long companyId, User actor, String actionType, String description, String details, String targetEmail, String targetRole) {
        try {
            Company company = companyRepository.findById(companyId).orElse(null);
            if (company == null) return;

            String actorName = actor != null ? actor.getName() : "System";
            CompanyActivityLog activityLog = CompanyActivityLog.builder()
                    .company(company)
                    .actor(actor)
                    .actorName(actorName)
                    .actionType(actionType)
                    .description(description)
                    .details(details)
                    .targetEmail(targetEmail)
                    .targetRole(targetRole)
                    .build();

            activityLogRepository.save(activityLog);
        } catch (Exception e) {
            log.error("Failed to log activity for companyId {}: {}", companyId, e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompanyActivityLogResponse> getActivityLogs(Long companyId, int page, int size, User currentUser) {
        verifyCompanyAccess(companyId, currentUser);

        int pageNum = Math.max(0, page);
        int pageSize = Math.max(1, Math.min(100, size));

        List<CompanyActivityLog> logs = activityLogRepository.findByCompanyIdOrderByCreatedAtDesc(
                companyId, PageRequest.of(pageNum, pageSize)).getContent();

        if (logs.isEmpty()) {
            return List.of();
        }

        return logs.stream().map(this::mapToResponse).collect(Collectors.toList());
    }

    private void verifyCompanyAccess(Long companyId, User currentUser) {
        if (currentUser == null) return;
        if (currentUser.getRole() == Role.ADMIN || currentUser.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        boolean isMember = memberRepository.existsByUserIdAndCompanyId(currentUser.getId(), companyId);
        if (!isMember) {
            Company company = companyRepository.findById(companyId).orElse(null);
            boolean userHasNoCompany = memberRepository.findByUserId(currentUser.getId()).isEmpty();
            if (company != null && userHasNoCompany) {
                com.hyrrapp.modules.company.entity.CompanyMember member = com.hyrrapp.modules.company.entity.CompanyMember.builder()
                        .company(company)
                        .user(currentUser)
                        .role(com.hyrrapp.modules.company.entity.CompanyRole.COMPANY_OWNER)
                        .status(com.hyrrapp.modules.company.entity.CompanyMemberStatus.ACTIVE)
                        .department("Management")
                        .title("Company Owner")
                        .accessType("FULL")
                        .joinedAt(java.time.LocalDateTime.now())
                        .lastActive(java.time.LocalDateTime.now())
                        .build();
                memberRepository.save(member);
                return;
            }
            throw new AccessDeniedException("Access denied: Not a member of company ID " + companyId);
        }
    }

    private CompanyActivityLogResponse mapToResponse(CompanyActivityLog log) {
        String iconType = switch (log.getActionType()) {
            case "INVITATION_SENT" -> "send";
            case "MEMBER_JOINED" -> "user-check";
            case "ROLE_CHANGED" -> "edit";
            case "MEMBER_REMOVED" -> "user-x";
            case "MEMBER_RESTORED" -> "rotate-ccw";
            case "ROLE_CONFIGURED" -> "shield";
            default -> "activity";
        };

        return CompanyActivityLogResponse.builder()
                .id(log.getId())
                .companyId(log.getCompany().getId())
                .actorName(log.getActorName() != null ? log.getActorName() : "System")
                .actionType(log.getActionType())
                .description(log.getDescription())
                .details(log.getDetails())
                .targetEmail(log.getTargetEmail())
                .targetRole(log.getTargetRole())
                .createdAt(log.getCreatedAt())
                .timestampFormatted(log.getCreatedAt() != null ? log.getCreatedAt().format(FORMATTER) : "Just Now")
                .relativeTime(getRelativeTimeString(log.getCreatedAt()))
                .iconType(iconType)
                .build();
    }

    private String getRelativeTimeString(LocalDateTime dateTime) {
        if (dateTime == null) return "Just Now";
        Duration duration = Duration.between(dateTime, LocalDateTime.now());
        long seconds = duration.getSeconds();
        if (seconds < 60) return "Just now";
        long minutes = duration.toMinutes();
        if (minutes < 60) return minutes + (minutes == 1 ? " minute ago" : " minutes ago");
        long hours = duration.toHours();
        if (hours < 24) return hours + (hours == 1 ? " hour ago" : " hours ago");
        long days = duration.toDays();
        return days + (days == 1 ? " day ago" : " days ago");
    }
}
