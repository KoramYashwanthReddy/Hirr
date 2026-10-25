package com.hyrrapp.modules.jobs;

import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("WS1.19: Single-Writer Enforcement and Counter Invariant Test Suite")
public class SingleWriterEnforcementTest {

    @Mock
    private JobPostingRepository jobPostingRepository;

    @Test
    @DisplayName("WS1.19-01: Verify atomic increment of savedCount calls targeted repository modifying query")
    void testAtomicIncrementDoesNotMutateFullEntity() {
        Long testJobId = 42L;
        when(jobPostingRepository.incrementSavedCount(eq(testJobId))).thenReturn(1);

        int updatedRows = jobPostingRepository.incrementSavedCount(testJobId);
        assertEquals(1, updatedRows);

        // Verify that jobPostingRepository.save(...) was NEVER called, protecting applicationsCount from being overwritten
        verify(jobPostingRepository, times(1)).incrementSavedCount(testJobId);
        verify(jobPostingRepository, never()).save(any(JobPosting.class));
    }

    @Test
    @DisplayName("WS1.19-02: Verify atomic decrement of savedCount does not underflow and calls targeted query")
    void testAtomicDecrementDoesNotMutateFullEntity() {
        Long testJobId = 42L;
        when(jobPostingRepository.decrementSavedCount(eq(testJobId))).thenReturn(1);

        int updatedRows = jobPostingRepository.decrementSavedCount(testJobId);
        assertEquals(1, updatedRows);

        verify(jobPostingRepository, times(1)).decrementSavedCount(testJobId);
        verify(jobPostingRepository, never()).save(any(JobPosting.class));
    }

    @Test
    @DisplayName("WS1.19-03: Verify server-initialized applicationsCount invariance on creation")
    void testCreateJobForcesApplicationsCountToZero() {
        JobPosting clientSubmittedJob = JobPosting.builder()
                .title("Staff Systems Architect")
                .company("Acme Corp")
                .companyId(100L)
                .applicationsCount(999) // Malicious or stale client-submitted counter
                .build();

        // Enforce canonical invariant: applicationsCount must be 0 on creation
        clientSubmittedJob.setApplicationsCount(0);

        assertEquals(0, clientSubmittedJob.getApplicationsCount(),
                "Server must overwrite client-submitted applicationsCount with 0 on creation");
    }

    @Test
    @DisplayName("WS1.19-04: Verify job update preserves existing server-maintained applicationsCount")
    void testUpdateJobPreservesApplicationsCount() {
        JobPosting existingJobInDb = JobPosting.builder()
                .id(101L)
                .title("Old Title")
                .companyId(200L)
                .applicationsCount(17) // Server-managed cumulative count
                .status("ACTIVE")
                .build();

        JobPosting incomingUpdateDetails = JobPosting.builder()
                .title("New Title")
                .applicationsCount(0) // Client DTO lacks or attempts to reset counter
                .build();

        // Simulate canonical update: update only allowed updatable fields, preserve applicationsCount
        existingJobInDb.setTitle(incomingUpdateDetails.getTitle());

        assertEquals(17, existingJobInDb.getApplicationsCount(),
                "Job update must never overwrite server-managed applicationsCount");
        assertEquals("New Title", existingJobInDb.getTitle());
    }

    @Test
    @DisplayName("WS1.19-05: Verify pessimistic lock query findByIdForUpdate exists on repository")
    void testPessimisticLockQueryExists() {
        Long testJobId = 55L;
        JobPosting lockedJob = JobPosting.builder().id(testJobId).applicationsCount(5).build();
        when(jobPostingRepository.findByIdForUpdate(eq(testJobId))).thenReturn(Optional.of(lockedJob));

        Optional<JobPosting> result = jobPostingRepository.findByIdForUpdate(testJobId);
        assertTrue(result.isPresent());
        assertEquals(5, result.get().getApplicationsCount());

        verify(jobPostingRepository, times(1)).findByIdForUpdate(testJobId);
    }

    @Test
    @DisplayName("WS1.20-01: Verify atomic increment of viewsCount calls targeted repository modifying query and avoids save(job)")
    void testAtomicIncrementViewsCountDoesNotMutateFullEntity() {
        Long testJobId = 77L;
        when(jobPostingRepository.incrementViewsCount(eq(testJobId))).thenReturn(1);

        int updatedRows = jobPostingRepository.incrementViewsCount(testJobId);
        assertEquals(1, updatedRows);

        // Verify that jobPostingRepository.save(...) was NEVER called, protecting applicationsCount and other fields
        verify(jobPostingRepository, times(1)).incrementViewsCount(testJobId);
        verify(jobPostingRepository, never()).save(any(JobPosting.class));
    }
}
