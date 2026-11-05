package com.hyrrapp.jobs.outbox;

import com.hyrrapp.common.search.outbox.SearchOutboxAction;
import com.hyrrapp.jobs.dto.CreateJobRequest;
import com.hyrrapp.jobs.model.JobPosting;
import com.hyrrapp.jobs.repository.JobAuditEventRepository;
import com.hyrrapp.jobs.repository.JobPostingRepository;
import com.hyrrapp.jobs.security.JobsPrincipal;
import com.hyrrapp.jobs.service.JobEntitlementQuotaService;
import com.hyrrapp.jobs.service.JobServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("Module 13: Outbox Failure Injection & Partial Commit Prevention Test (AC-07)")
class JobSearchOutboxFailureInjectionTest {

    @Mock
    private JobPostingRepository jobRepository;

    @Mock
    private JobAuditEventRepository auditEventRepository;

    @Mock
    private JobSearchOutboxService searchOutboxService;

    @Test
    @DisplayName("AC-07: When outbox persistence fails, business transaction must fail and not commit partially")
    void testOutboxPersistenceFailure_preventsBusinessCommit() {
        JobServiceImpl jobService = new JobServiceImpl(
                jobRepository,
                auditEventRepository,
                new JobEntitlementQuotaService(),
                null,
                searchOutboxService
        );

        Long companyId = 2002L;
        JobsPrincipal principal = JobsPrincipal.builder()
                .userId(99L)
                .email("recruiter@comp2002.com")
                .role("RECRUITER")
                .companyId(companyId)
                .build();

        CreateJobRequest request = CreateJobRequest.builder()
                .title("Database Reliability Architect")
                .description("Focus on ACID compliance and outbox atomicity")
                .department("Reliability")
                .build();

        JobPosting mockSavedJob = JobPosting.builder()
                .id(777L)
                .companyId(companyId)
                .recruiterId(99L)
                .title("Database Reliability Architect")
                .description("Focus on ACID compliance and outbox atomicity")
                .build();

        when(jobRepository.save(any(JobPosting.class))).thenReturn(mockSavedJob);

        // Inject outbox failure
        doThrow(new DataIntegrityViolationException("Simulated outbox disk failure or constraint violation"))
                .when(searchOutboxService).recordJobEvent(eq(mockSavedJob), eq(SearchOutboxAction.CREATED), eq(principal));

        assertThatThrownBy(() -> jobService.createJob(companyId, request, principal))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("Simulated outbox disk failure");

        // Verify outbox was called and threw, preventing any successful return
        verify(searchOutboxService).recordJobEvent(eq(mockSavedJob), eq(SearchOutboxAction.CREATED), eq(principal));
    }
}

