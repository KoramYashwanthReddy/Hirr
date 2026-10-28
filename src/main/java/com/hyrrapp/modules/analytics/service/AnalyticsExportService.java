package com.hyrrapp.modules.analytics.service;

import com.hyrrapp.modules.analytics.dto.AnalyticsExportRequest;

import java.time.LocalDate;

public interface AnalyticsExportService {

    byte[] exportApplicationsCsv(Long companyId, Long candidateUserId, LocalDate from, LocalDate to, Long actorId, String actorEmail);

    byte[] exportCompanyRecruitmentCsv(Long companyId, LocalDate from, LocalDate to, Long actorId, String actorEmail);

    byte[] exportPlatformSummaryCsv(LocalDate from, LocalDate to, Long actorId, String actorEmail);

    byte[] exportCompanyUsageCsv(Long companyId, Long actorId, String actorEmail);

    byte[] exportJobsCsv(Long companyId, LocalDate from, LocalDate to, Long actorId, String actorEmail);

    byte[] exportRecruiterWorkloadCsv(Long companyId, Long actorId, String actorEmail);

    String sanitizeForCsv(String value);
}
