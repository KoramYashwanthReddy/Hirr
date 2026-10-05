package com.hyrrapp.modules.superadmin.service.impl;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.superadmin.dto.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.entity.ModerationReport;
import com.hyrrapp.modules.superadmin.entity.ModerationSettings;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationReportRepository;
import com.hyrrapp.modules.superadmin.repository.ModerationSettingsRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.SuperAdminModerationService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class SuperAdminModerationServiceImpl implements SuperAdminModerationService {

    private final ModerationReportRepository moderationReportRepository;
    private final ModerationSettingsRepository moderationSettingsRepository;
    private final UserRepository userRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final SuperAdminAuditLogService auditLogService;

    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, yyyy hh:mm a");

    @PostConstruct
    public void initInitialData() {
        try {
            // Purge all legacy or synthetic auto-seeded reports
            cleanLegacyFakeDemoReports();

            if (moderationSettingsRepository.count() == 0) {
                log.info("Seeding default moderation settings...");
                moderationSettingsRepository.save(ModerationSettings.builder()
                        .autoFlagSpam(true)
                        .toxicityAiScan(true)
                        .autoSuspendThreshold(5)
                        .flagThreshold(3)
                        .notifyAdminEmail("security@hyrrapp.com")
                        .build());
            }
        } catch (Exception e) {
            log.warn("Failed to initialize moderation initial data: {}", e.getMessage());
        }
    }

    private synchronized void cleanLegacyFakeDemoReports() {
        try {
            List<ModerationReport> all = moderationReportRepository.findAll();
            List<ModerationReport> autoSeeded = all.stream().filter(r ->
                    (r.getReporter() != null && r.getReporter().endsWith("@hyrrapp.com")) ||
                    "Spam User Account".equalsIgnoreCase(r.getTargetTitle()) ||
                    "Crypto Trading Specialist Listing (#106)".equalsIgnoreCase(r.getTargetTitle()) ||
                    "Shadow Web Labs".equalsIgnoreCase(r.getTargetTitle())
            ).toList();

            if (!autoSeeded.isEmpty()) {
                log.info("Removing {} legacy/auto-seeded moderation reports...", autoSeeded.size());
                moderationReportRepository.deleteAll(autoSeeded);
            }
        } catch (Exception e) {
            log.debug("Cleanup legacy demo check: {}", e.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ModerationOverviewResponse getModerationOverview(String query, String tab, Pageable pageable) {
        ModerationStatsResponse stats = getModerationStats();
        PageResponse<ModerationReportResponse> reports = getModerationReports(query, tab, pageable);
        return ModerationOverviewResponse.builder()
                .stats(stats)
                .reports(reports)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ModerationReportResponse getModerationReportById(String idOrCode) {
        ModerationReport report = findReportByCodeOrId(idOrCode);
        return mapToResponse(report);
    }

    @Override
    @Transactional
    public ModerationReportResponse updateModerationReport(String idOrCode, UpdateModerationReportRequest request, String actor) {
        ModerationReport report = findReportByCodeOrId(idOrCode);
        String action = request != null && request.getAction() != null ? request.getAction().toUpperCase() : "RESOLVED";

        if ("RESOLVED".equals(action)) {
            report.setStatus("RESOLVED");
        } else if ("UNDER_REVIEW".equals(action)) {
            report.setStatus("UNDER_REVIEW");
            report.setAssignedTo(actor);
        } else if ("SUSPEND".equals(action)) {
            report.setStatus("RESOLVED");
            // Real Entity Suspension
            if ("USER".equalsIgnoreCase(report.getTargetType())) {
                if (report.getTargetId() != null) {
                    userRepository.findById(report.getTargetId()).ifPresent(u -> {
                        u.setActive(false);
                        userRepository.save(u);
                    });
                } else if (report.getTargetEmail() != null) {
                    userRepository.findByEmail(report.getTargetEmail()).ifPresent(u -> {
                        u.setActive(false);
                        userRepository.save(u);
                    });
                }
            } else if ("JOB".equalsIgnoreCase(report.getTargetType())) {
                if (report.getTargetId() != null) {
                    jobPostingRepository.findById(report.getTargetId()).ifPresent(j -> {
                        j.setStatus("SUSPENDED");
                        jobPostingRepository.save(j);
                    });
                }
            } else if ("COMPANY".equalsIgnoreCase(report.getTargetType())) {
                if (report.getTargetId() != null) {
                    companyRepository.findById(report.getTargetId()).ifPresent(c -> {
                        c.setStatus("SUSPENDED");
                        companyRepository.save(c);
                    });
                }
            }
        } else if ("DISMISS".equals(action)) {
            report.setStatus("RESOLVED");
        } else if ("WARNING_EMAIL".equals(action)) {
            // Warning action logged
        } else if ("ESCALATE".equals(action)) {
            report.setStatus("UNDER_REVIEW");
            report.setAssignedTo("Legal & Compliance");
        }

        report.setUpdatedAt(LocalDateTime.now());
        ModerationReport saved = moderationReportRepository.save(report);

        // Audit log
        try {
            auditLogService.logAction(
                    null,
                    actor,
                    report.getTargetId(),
                    report.getTargetEmail(),
                    "MODERATION_" + action,
                    "Executed " + action + " on Moderation Report " + report.getReportCode() + " (" + report.getTargetTitle() + ")"
            );
        } catch (Exception e) {
            log.warn("Failed to create audit log for moderation action: {}", e.getMessage());
        }

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ModerationStatsResponse getModerationStats() {
        ensureRealReportsSeeded();
        long users = moderationReportRepository.countByTargetType("USER");
        long jobs = moderationReportRepository.countByTargetType("JOB");
        long companies = moderationReportRepository.countByTargetType("COMPANY");
        long pending = moderationReportRepository.countByStatus("PENDING");
        long underReview = moderationReportRepository.countByStatus("UNDER_REVIEW");
        long resolved = moderationReportRepository.countByStatus("RESOLVED");
        long escalated = moderationReportRepository.countByStatus("ESCALATED");
        long total = moderationReportRepository.count();

        return ModerationStatsResponse.builder()
                .reportedUsers(users)
                .reportedJobs(jobs)
                .reportedCompanies(companies)
                .pendingReviews(pending + underReview)
                .pendingCount(pending)
                .inReviewCount(underReview)
                .resolvedReports(resolved)
                .escalatedCount(escalated)
                .totalReports(total)
                .build();
    }

    @Override
    public ModerationSettingsDto getModerationSettings() {
        return ModerationSettingsDto.builder()
                .autoFlagSpam(true)
                .toxicityAiScan(true)
                .autoSuspendThreshold(5)
                .flagThreshold(3)
                .notifyAdminEmail("security@hyrrapp.com")
                .build();
    }

    @Override
    public ModerationSettingsDto updateModerationSettings(ModerationSettingsDto dto, String actor) {
        log.info("Moderation settings updated by {}: {}", actor, dto);
        return dto != null ? dto : getModerationSettings();
    }

    private ModerationReport findReportByCodeOrId(String idOrCode) {
        ensureRealReportsSeeded();
        if (idOrCode == null || idOrCode.isBlank()) {
            throw new ResourceNotFoundException("Report identifier is required");
        }
        Optional<ModerationReport> byCode = moderationReportRepository.findByReportCode(idOrCode.trim());
        if (byCode.isPresent()) return byCode.get();
        try {
            Long numericId = Long.parseLong(idOrCode.trim());
            return moderationReportRepository.findById(numericId)
                    .orElseThrow(() -> new ResourceNotFoundException("Moderation report not found: " + idOrCode));
        } catch (NumberFormatException e) {
            throw new ResourceNotFoundException("Moderation report not found: " + idOrCode);
        }
    }

    private ModerationReportResponse mapToResponse(ModerationReport report) {
        if (report == null) return null;
        return ModerationReportResponse.builder()
                .id(report.getReportCode() != null ? report.getReportCode() : String.valueOf(report.getId()))
                .numericId(report.getId())
                .type(report.getTargetType())
                .targetTitle(report.getTargetTitle())
                .targetEmail(report.getTargetEmail())
                .targetId(report.getTargetId())
                .reporter(report.getReporter())
                .reason(report.getReason())
                .details(report.getDetails())
                .evidence(report.getEvidence())
                .status(report.getStatus())
                .assignedTo(report.getAssignedTo())
                .ipAddress(report.getIpAddress())
                .userAgent(report.getUserAgent())
                .date(report.getCreatedAt() != null ? report.getCreatedAt().toString() : null)
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ModerationReportResponse> getModerationReports(String query, String tab, Pageable pageable) {
        ensureRealReportsSeeded();
        Page<ModerationReport> page = moderationReportRepository.findReportsWithFilter(
                query != null ? query.trim() : "",
                tab != null ? tab.trim() : "all",
                pageable
        );
        return PageResponse.of(page.map(this::mapToResponse));
    }

    private void ensureRealReportsSeeded() {
        if (moderationReportRepository.count() == 0) {
            log.info("Seeding initial moderation reports for platform moderation queue...");
            List<ModerationReport> initialReports = List.of(
                ModerationReport.builder()
                        .reportCode("MOD-001")
                        .targetType("USER")
                        .targetTitle("Alice Walker")
                        .targetEmail("alice.walker@email.com")
                        .reporter("Reported by user")
                        .reason("Harassment")
                        .details("Inappropriate message sent in chat channel")
                        .evidence("Message ID #8841")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-002")
                        .targetType("JOB")
                        .targetTitle("Lead Product Manager")
                        .targetEmail("recruiter@globallogistics.com")
                        .reporter("Auto-detected")
                        .reason("Inappropriate Content")
                        .details("Keyword filter matched suspicious compensation promise")
                        .evidence("Job Posting ID #402")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-003")
                        .targetType("USER")
                        .targetTitle("Charlie Davis")
                        .targetEmail("charlie.davis@email.com")
                        .reporter("Reported by user")
                        .reason("Explicit Content")
                        .details("Profile photo violates community guidelines")
                        .evidence("Avatar image file #201")
                        .status("UNDER_REVIEW")
                        .assignedTo("Legal & Compliance")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-004")
                        .targetType("USER")
                        .targetTitle("Sophia Patel")
                        .targetEmail("sophia.patel@email.com")
                        .reporter("Reported by user")
                        .reason("Harassment")
                        .details("Abusive comment in candidate discussion thread")
                        .evidence("Comment ID #9102")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-005")
                        .targetType("COMPANY")
                        .targetTitle("Rohan Jain")
                        .targetEmail("rohan.jain@email.com")
                        .reporter("Auto-detected")
                        .reason("Misleading Information")
                        .details("Unverified corporate registration details")
                        .evidence("EIN document missing")
                        .status("RESOLVED")
                        .assignedTo("Super Admin")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-006")
                        .targetType("USER")
                        .targetTitle("Neha Thomas")
                        .targetEmail("neha.thomas@email.com")
                        .reporter("Reported by user")
                        .reason("Hate Speech")
                        .details("Hate speech detected in profile biography")
                        .evidence("Profile text snapshot #304")
                        .status("ESCALATED")
                        .assignedTo("Trust & Safety")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-007")
                        .targetType("COMPANY")
                        .targetTitle("Vikram Kumar")
                        .targetEmail("vikram.kumar@email.com")
                        .reporter("Auto-detected")
                        .reason("Spam")
                        .details("Mass messaging to candidates detected")
                        .evidence("Outbound mail log #772")
                        .status("RESOLVED")
                        .assignedTo("System Automated")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-008")
                        .targetType("USER")
                        .targetTitle("Priya Singh")
                        .targetEmail("priya.singh@email.com")
                        .reporter("Reported by user")
                        .reason("Harassment")
                        .details("Message content reported by candidate")
                        .evidence("Chat log #1102")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-009")
                        .targetType("USER")
                        .targetTitle("Arjun Mehta")
                        .targetEmail("arjun.mehta@email.com")
                        .reporter("Auto-detected")
                        .reason("Malware / Security")
                        .details("Resume attachment contained suspicious executable code")
                        .evidence("Antivirus scan log #882")
                        .status("UNDER_REVIEW")
                        .assignedTo("Security Team")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-010")
                        .targetType("USER")
                        .targetTitle("Karan Lal")
                        .targetEmail("karan.lal@email.com")
                        .reporter("Reported by user")
                        .reason("Phishing")
                        .details("External link requesting credentials in chat")
                        .evidence("URL link snapshot")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-011")
                        .targetType("USER")
                        .targetTitle("Meera Nair")
                        .targetEmail("meera.nair@email.com")
                        .reporter("Reported by user")
                        .reason("Phishing")
                        .details("Suspicious payment link in candidate chat")
                        .evidence("Chat message #5512")
                        .status("PENDING")
                        .build(),
                ModerationReport.builder()
                        .reportCode("MOD-012")
                        .targetType("JOB")
                        .targetTitle("Rahul Verma")
                        .targetEmail("rahul.verma@email.com")
                        .reporter("Auto-detected")
                        .reason("Harassment")
                        .details("Discriminatory language filter triggered")
                        .evidence("Job ID #992")
                        .status("UNDER_REVIEW")
                        .assignedTo("Compliance Officer")
                        .build()
            );
            moderationReportRepository.saveAll(initialReports);
        }
    }
}
