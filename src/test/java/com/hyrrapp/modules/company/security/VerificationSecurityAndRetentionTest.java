package com.hyrrapp.modules.company.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.config.RateLimiterProperties;
import com.hyrrapp.config.RedisRateLimitService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.config.redis.RedisKeyService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.DataRetentionCleanupSummary;
import com.hyrrapp.modules.company.dto.DataRetentionPolicyDto;
import com.hyrrapp.modules.company.dto.VerificationReportFilter;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.*;
import com.hyrrapp.modules.company.service.VerificationDocumentService;
import com.hyrrapp.modules.company.service.impl.VerificationDataRetentionServiceImpl;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("Module 28: Company Verification Security, Privacy, Rate Limiting & Data Retention Tests")
class VerificationSecurityAndRetentionTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private CompanyRepository companyRepository;

    @Mock
    private CompanyMemberRepository memberRepository;

    @Mock
    private CompanyVerificationCaseRepository caseRepository;

    @Mock
    private VerificationDocumentRepository documentRepository;

    @Mock
    private VerificationAuditEventRepository auditEventRepository;

    @Mock
    private VerificationReportExportRepository exportRepository;

    @Mock
    private VerificationBackgroundJobRepository jobRepository;

    @Mock
    private CompanyVerificationSyncEventRepository syncEventRepository;

    @Mock
    private CacheService cacheService;

    @Mock
    private RedisKeyService redisKeyService;

    private VerificationSecurityProperties securityProperties;
    private VerificationDataRetentionServiceImpl retentionService;
    private RedisRateLimitService redisRateLimitService;

    private User adminUser;
    private User companyOwnerUser;
    private User reviewerUser;
    private Company companyA;
    private Company companyB;

    @BeforeEach
    void setUp() {
        securityProperties = new VerificationSecurityProperties();
        retentionService = new VerificationDataRetentionServiceImpl(
                securityProperties,
                exportRepository,
                jobRepository,
                syncEventRepository,
                documentRepository,
                auditEventRepository,
                caseRepository
        );

        when(redisKeyService.getRateLimitKey(any(), any())).thenAnswer(inv -> "rate:" + inv.getArgument(0) + ":" + inv.getArgument(1));
        redisRateLimitService = new RedisRateLimitService(cacheService, redisKeyService);

        adminUser = User.builder().id(1L).email("admin@hyrrapp.com").role(Role.SUPER_ADMIN).enabled(true).build();
        companyOwnerUser = User.builder().id(2L).email("owner@companya.com").role(Role.COMPANY_OWNER).enabled(true).build();
        reviewerUser = User.builder().id(3L).email("reviewer@hyrrapp.com").role(Role.MODERATOR).enabled(true).build();

        companyA = Company.builder().id(100L).name("Company A").build();
        companyB = Company.builder().id(200L).name("Company B").build();

        CompanyVerificationCase placeholderCase = CompanyVerificationCase.builder().id(1L).build();
        Page<CompanyVerificationCase> page = new PageImpl<>(List.of(placeholderCase));
        when(caseRepository.findAll(any(PageRequest.class))).thenReturn(page);
    }

    @Nested
    @DisplayName("Data Retention, Archival & Privacy Tests")
    class DataRetentionTests {

        @Test
        @DisplayName("Should execute retention cleanup, purging expired exports, completed jobs, and scrubbing infected documents")
        void testExecuteRetentionCleanup() {
            when(exportRepository.deleteExpiredExports(any(LocalDateTime.class))).thenReturn(5);
            when(jobRepository.deleteCompletedJobsBefore(any(LocalDateTime.class))).thenReturn(12);
            when(jobRepository.deleteDeadLetteredJobsBefore(any(LocalDateTime.class))).thenReturn(3);
            when(syncEventRepository.deleteProcessedEventsBefore(any(LocalDateTime.class))).thenReturn(20);
            when(documentRepository.scrubQuarantinedDocumentData(any(LocalDateTime.class))).thenReturn(2);

            DataRetentionCleanupSummary summary = retentionService.executeRetentionCleanup("admin@hyrrapp.com");

            assertThat(summary).isNotNull();
            assertThat(summary.getExpiredExportsPurged()).isEqualTo(5);
            assertThat(summary.getCompletedJobsPurged()).isEqualTo(12);
            assertThat(summary.getDeadLetteredJobsPurged()).isEqualTo(3);
            assertThat(summary.getProcessedSyncEventsPurged()).isEqualTo(20);
            assertThat(summary.getQuarantinedDocPayloadsScrubbed()).isEqualTo(2);
            assertThat(summary.getStatus()).isEqualTo("SUCCESS");

            verify(auditEventRepository).save(any(VerificationAuditEvent.class));
        }

        @Test
        @DisplayName("Should retrieve and update retention policy configuration")
        void testGetAndUpdateRetentionPolicy() {
            DataRetentionPolicyDto initial = retentionService.getRetentionPolicy();
            assertThat(initial.getExportRetentionDays()).isEqualTo(7);
            assertThat(initial.getCompletedJobRetentionDays()).isEqualTo(30);

            DataRetentionPolicyDto update = DataRetentionPolicyDto.builder()
                    .exportRetentionDays(14)
                    .completedJobRetentionDays(45)
                    .automatedRetentionEnabled(false)
                    .build();

            DataRetentionPolicyDto updated = retentionService.updateRetentionPolicy(update, "admin@hyrrapp.com");
            assertThat(updated.getExportRetentionDays()).isEqualTo(14);
            assertThat(updated.getCompletedJobRetentionDays()).isEqualTo(45);
            assertThat(updated.isAutomatedRetentionEnabled()).isFalse();

            verify(auditEventRepository).save(any(VerificationAuditEvent.class));
        }
    }

    @Nested
    @DisplayName("Redis Failure Behavior & Fallback Rate Limiter Tests")
    class RedisFailureAndRateLimitTests {

        @Test
        @DisplayName("Should consume Redis counter when Redis is healthy")
        void testRedisHealthy_ConsumesSuccessfully() {
            when(cacheService.increment(anyString(), anyLong(), anyLong())).thenReturn(5L);

            boolean allowed = redisRateLimitService.tryConsume("verif_export", "user:admin@hyrrapp.com", 15);
            assertThat(allowed).isTrue();
            assertThat(redisRateLimitService.isDegraded()).isFalse();
        }

        @Test
        @DisplayName("Should reject request when Redis counter exceeds limit")
        void testRedisHealthy_RejectsWhenLimitExceeded() {
            when(cacheService.increment(anyString(), anyLong(), anyLong())).thenReturn(16L);

            boolean allowed = redisRateLimitService.tryConsume("verif_export", "user:admin@hyrrapp.com", 15);
            assertThat(allowed).isFalse();
        }

        @Test
        @DisplayName("Should activate bounded in-memory fallback when Redis is unavailable, maintaining rate limiting")
        void testRedisUnavailable_FallsBackToBoundedInMemoryLimiter() {
            // Simulate Redis network timeout or outage returning null
            when(cacheService.increment(anyString(), anyLong(), anyLong())).thenReturn(null);

            // Bounded in-memory fallback should enforce the limit of 3 requests
            boolean req1 = redisRateLimitService.tryConsume("verif_upload", "user:tester@comp.com", 3);
            boolean req2 = redisRateLimitService.tryConsume("verif_upload", "user:tester@comp.com", 3);
            boolean req3 = redisRateLimitService.tryConsume("verif_upload", "user:tester@comp.com", 3);
            boolean req4 = redisRateLimitService.tryConsume("verif_upload", "user:tester@comp.com", 3);

            assertThat(req1).isTrue();
            assertThat(req2).isTrue();
            assertThat(req3).isTrue();
            assertThat(req4).isFalse(); // 4th request must be blocked even when Redis is down!

            assertThat(redisRateLimitService.isDegraded()).isTrue();
        }
    }

    @Nested
    @DisplayName("Input Validation & Query Sanitization Tests")
    class InputValidationTests {

        @Test
        @DisplayName("Should reject startDate after endDate in VerificationReportFilter")
        void testFilterDateValidation_StartDateAfterEndDateThrows() {
            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .startDate(LocalDate.of(2026, 10, 15))
                    .endDate(LocalDate.of(2026, 10, 1))
                    .build();

            assertThatThrownBy(filter::validateFilter)
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("startDate cannot be after endDate");
        }

        @Test
        @DisplayName("Should reject search query exceeding maximum allowed length")
        void testFilterSearchValidation_OversizedQueryThrows() {
            String oversizedSearch = "a".repeat(101);
            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .search(oversizedSearch)
                    .build();

            assertThatThrownBy(filter::validateFilter)
                    .isInstanceOf(BadRequestException.class)
                    .hasMessageContaining("Search query cannot exceed 100 characters");
        }

        @Test
        @DisplayName("Should accept valid filter parameters")
        void testFilterValidation_ValidParameters() {
            VerificationReportFilter filter = VerificationReportFilter.builder()
                    .startDate(LocalDate.of(2026, 9, 1))
                    .endDate(LocalDate.of(2026, 9, 30))
                    .search("Acme Corp")
                    .build();

            filter.validateFilter(); // Should not throw
            assertThat(filter.getEffectiveStartDateTime()).isEqualTo(LocalDate.of(2026, 9, 1).atStartOfDay());
        }
    }

    @Nested
    @DisplayName("Security Log Sanitizer Tests")
    class SecurityLogSanitizerTests {

        @Test
        @DisplayName("Should strip CRLF characters to prevent Log Forging / Log Injection (CWE-117)")
        void testSanitize_StripsNewlinesAndCarriageReturns() {
            String maliciousInput = "Acme Corp\r\n[CRITICAL] Admin password reset by hacker\r\n";
            String sanitized = SecurityLogSanitizer.sanitize(maliciousInput);

            assertThat(sanitized).doesNotContain("\r");
            assertThat(sanitized).doesNotContain("\n");
            assertThat(sanitized).isEqualTo("Acme Corp__[CRITICAL] Admin password reset by hacker__");
        }

        @Test
        @DisplayName("Should truncate excessively long input before logging")
        void testSanitize_TruncatesExcessiveLength() {
            String longInput = "x".repeat(300);
            String sanitized = SecurityLogSanitizer.sanitize(longInput);

            assertThat(sanitized.length()).isEqualTo(200);
            assertThat(sanitized).endsWith("...");
        }

        @Test
        @DisplayName("Should mask sensitive secrets showing only last 4 characters")
        void testMaskSensitive_MasksAppropriately() {
            assertThat(SecurityLogSanitizer.maskSensitive("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.secret1234")).endsWith("1234");
            assertThat(SecurityLogSanitizer.maskSensitive("1234")).isEqualTo("****");
            assertThat(SecurityLogSanitizer.maskSensitive("")).isEqualTo("[EMPTY]");
        }
    }

    @Nested
    @DisplayName("Document Security & Path Traversal Sanitization Tests")
    class DocumentSecurityTests {

        @Test
        @DisplayName("Should sanitize path traversal attempts in filenames")
        void testSanitizeFilename_PathTraversalNeutralized() {
            String unsafe1 = "../../etc/passwd";
            String unsafe2 = "..\\..\\windows\\system32\\cmd.exe";
            String unsafe3 = "document;rm -rf /;.pdf";

            String clean1 = VerificationDocumentService.sanitizeFilenameForHeader(unsafe1);
            String clean2 = VerificationDocumentService.sanitizeFilenameForHeader(unsafe2);
            String clean3 = VerificationDocumentService.sanitizeFilenameForHeader(unsafe3);

            assertThat(clean1).isEqualTo("passwd");
            assertThat(clean2).isEqualTo("cmd.exe");
            assertThat(clean3).doesNotContain(";");
        }
    }
}
