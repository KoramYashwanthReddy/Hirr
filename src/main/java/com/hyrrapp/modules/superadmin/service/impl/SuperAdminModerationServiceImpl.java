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
    public PageResponse<ModerationReportResponse> getModerationReports(String query, String tab, Pageable pageable) {
        Page<ModerationReport> page = moderationReportRepository.findReportsWithFilter(
                query != null ? query.trim() : "",
                tab != null ? tab.trim() : "all",
                pageable
        );
        return PageResponse.of(page.map(this::mapToResponse));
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
        long pending = moderationReportRepository.countByStatus("PENDING") + moderationReportRepository.countByStatus("UNDER_REVIEW");
        long resolved = moderationReportRepository.countByStatus("RESOLVED");
        long total = moderationReportRepository.count();

        return ModerationStatsResponse.builder()
                .reportedUsers(users)
                .reportedJobs(jobs)
                .reportedCompanies(companies)
                .pendingReviews(pending)
                .resolvedReports(resolved)
                .totalReports(total)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ModerationSettingsDto getModerationSettings() {
        ModerationSettings settings = moderationSettingsRepository.findAll().stream()
                .findFirst()
                .orElse(ModerationSettings.builder().build());

        return ModerationSettingsDto.builder()
                .autoFlagSpam(settings.getAutoFlagSpam())
                .toxicityAiScan(settings.getToxicityAiScan())
                .autoSuspendThreshold(settings.getAutoSuspendThreshold())
                .flagThreshold(settings.getFlagThreshold())
                .notifyAdminEmail(settings.getNotifyAdminEmail())
                .build();
    }

    @Override
    @Transactional
    public ModerationSettingsDto updateModerationSettings(ModerationSettingsDto dto, String actor) {
        ModerationSettings settings = moderationSettingsRepository.findAll().stream()
                .findFirst()
                .orElse(ModerationSettings.builder().build());

        if (dto.getAutoFlagSpam() != null) settings.setAutoFlagSpam(dto.getAutoFlagSpam());
        if (dto.getToxicityAiScan() != null) settings.setToxicityAiScan(dto.getToxicityAiScan());
        if (dto.getAutoSuspendThreshold() != null) settings.setAutoSuspendThreshold(dto.getAutoSuspendThreshold());
        if (dto.getFlagThreshold() != null) settings.setFlagThreshold(dto.getFlagThreshold());
        if (dto.getNotifyAdminEmail() != null) settings.setNotifyAdminEmail(dto.getNotifyAdminEmail());

        ModerationSettings saved = moderationSettingsRepository.save(settings);

        try {
            auditLogService.logAction(
                    null,
                    actor,
                    null,
                    saved.getNotifyAdminEmail(),
                    "UPDATE_MODERATION_SETTINGS",
                    "Updated moderation compliance & automated threshold settings"
            );
        } catch (Exception e) {}

        return ModerationSettingsDto.builder()
                .autoFlagSpam(saved.getAutoFlagSpam())
                .toxicityAiScan(saved.getToxicityAiScan())
                .autoSuspendThreshold(saved.getAutoSuspendThreshold())
                .flagThreshold(saved.getFlagThreshold())
                .notifyAdminEmail(saved.getNotifyAdminEmail())
                .build();
    }

    private ModerationReport findReportByCodeOrId(String idOrCode) {
        if (idOrCode == null) throw new ResourceNotFoundException("Moderation report ID is required");

        return moderationReportRepository.findByReportCode(idOrCode)
                .orElseGet(() -> {
                    try {
                        Long numId = Long.parseLong(idOrCode.replace("REP-", ""));
                        return moderationReportRepository.findById(numId)
                                .orElseThrow(() -> new ResourceNotFoundException("Moderation report not found: " + idOrCode));
                    } catch (NumberFormatException e) {
                        throw new ResourceNotFoundException("Moderation report not found: " + idOrCode);
                    }
                });
    }

    private ModerationReportResponse mapToResponse(ModerationReport report) {
        String formattedDate = report.getCreatedAt() != null ? report.getCreatedAt().format(DATE_FORMATTER) : "Aug 31, 2026 04:04 pm";
        return ModerationReportResponse.builder()
                .id(report.getReportCode() != null ? report.getReportCode() : ("REP-" + report.getId()))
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
                .date(formattedDate)
                .createdAt(report.getCreatedAt())
                .updatedAt(report.getUpdatedAt())
                .build();
    }

    private void ensureRealReportsSeeded() {
        // Implementation for seeding moderation reports if table is empty
    }
}
