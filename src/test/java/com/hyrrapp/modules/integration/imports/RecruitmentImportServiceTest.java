package com.hyrrapp.modules.integration.imports;

import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.imports.entity.ExternalResourceMapping;
import com.hyrrapp.modules.integration.imports.model.ImportItemStatus;
import com.hyrrapp.modules.integration.imports.repository.*;
import com.hyrrapp.modules.integration.imports.service.RecruitmentImportService;
import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.sync.entity.SynchronizationRun;
import com.hyrrapp.modules.integration.sync.model.*;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.Map;
import java.util.Optional;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecruitmentImportServiceTest {
    @Mock ExternalResourceMappingRepository mappingRepository;
    @Mock ImportItemRepository itemRepository;
    @Mock JobPostingRepository jobRepository;
    @Mock CompanyRepository companyRepository;
    @InjectMocks RecruitmentImportService service;

    @Test void importsJobAsDraftAndCreatesMapping() {
        when(companyRepository.existsById(7L)).thenReturn(true);
        when(companyRepository.findById(7L)).thenReturn(Optional.of(Company.builder().id(7L).name("Acme").build()));
        when(mappingRepository.findByInstanceIdAndResourceTypeAndExternalResourceId(any(), any(), any())).thenReturn(Optional.empty());
        when(jobRepository.saveAndFlush(any(JobPosting.class))).thenAnswer(inv -> { JobPosting j = inv.getArgument(0); j.setId(99L); return j; });
        var result = service.importRecord(run(), instance(), Map.of("id", 123, "name", "Backend Engineer"));
        assertThat(result.status()).isEqualTo(ImportItemStatus.IMPORTED);
        verify(jobRepository).saveAndFlush(argThat(j -> "DRAFT".equals(j.getStatus()) && j.getCompanyId().equals(7L)));
        verify(mappingRepository).saveAndFlush(argThat(m -> m.getInternalResourceId().equals(99L)));
    }

    @Test void existingMappingIsIdempotent() {
        when(companyRepository.existsById(7L)).thenReturn(true);
        var mapping = ExternalResourceMapping.builder().internalResourceId(99L).build();
        when(mappingRepository.findByInstanceIdAndResourceTypeAndExternalResourceId(any(), any(), any())).thenReturn(Optional.of(mapping));
        var result = service.importRecord(run(), instance(), Map.of("id", 123, "name", "Backend Engineer"));
        assertThat(result.status()).isEqualTo(ImportItemStatus.DUPLICATE);
        verify(jobRepository, never()).saveAndFlush(any());
    }

    @Test void candidatesAreReportedUnsupported() {
        var candidateRun = run(); candidateRun.setOperation("READ_CANDIDATES");
        var result = service.importRecord(candidateRun, instance(), Map.of("id", 123, "first_name", "A"));
        assertThat(result.status()).isEqualTo(ImportItemStatus.UNSUPPORTED);
    }

    private SynchronizationRun run() { return SynchronizationRun.builder().id(5L).instanceId(11L).providerId("greenhouse-ats").operation("READ_JOBS").initiatedBy("admin@example.com").status(SynchronizationRunStatus.RUNNING).triggerType(SynchronizationTriggerType.MANUAL).scope(IntegrationScope.COMPANY).build(); }
    private IntegrationInstance instance() { return IntegrationInstance.builder().id(11L).providerId("greenhouse-ats").companyId(7L).build(); }
}
