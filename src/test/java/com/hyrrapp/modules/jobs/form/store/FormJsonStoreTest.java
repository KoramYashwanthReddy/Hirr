package com.hyrrapp.modules.jobs.form.store;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.jobs.form.document.FormSnapshot;
import com.hyrrapp.modules.jobs.form.document.FormVersionSnapshot;
import com.hyrrapp.modules.jobs.form.enums.JobFormVersionStatus;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FormJsonStoreTest {
    private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
    private final JobPostingRepository jobs = mock(JobPostingRepository.class);
    private final CompanyRepository companies = mock(CompanyRepository.class);
    private final FormJsonStore forms = new FormJsonStore(jobs, companies, mapper);
    private final FormVersionJsonStore versions = new FormVersionJsonStore(forms, mapper);

    @Test
    void jobFormPreservesVersionIdsInJsonbAndExcludesOtherTenant() {
        JobPosting job = JobPosting.builder().id(10L).companyId(20L).build();
        when(jobs.findByIdForUpdate(10L)).thenReturn(Optional.of(job));
        when(jobs.findById(10L)).thenReturn(Optional.of(job));
        when(jobs.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenAnswer(invocation -> new PageImpl<>(List.of(job)));
        when(companies.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        FormSnapshot form = forms.save(FormSnapshot.builder().id(30L).companyId(20L).jobId(10L)
                .name("Application").currentDraftVersion(2).publishedVersion(1).build());
        versions.save(FormVersionSnapshot.builder().id(40L).formId(form.getId()).versionNumber(1)
                .status(JobFormVersionStatus.PUBLISHED).schemaJson("[{\"fieldKey\":\"name\"}]").build());

        assertThat(job.getFormSchema().path("forms")).hasSize(1);
        assertThat(job.getFormSchema().path("forms").get(0).path("versions").get(0).path("id").asLong())
                .isEqualTo(40L);
        assertThat(forms.findByCompanyIdAndJobId(99L, 10L)).isEmpty();
        verify(jobs, atLeastOnce()).save(job);
    }

    @Test
    void reusableTemplateHasNoJobParentAndKeepsPublishedVersion() {
        Company company = Company.builder().id(20L).name("Acme").domain("acme.test").build();
        when(companies.findByIdForUpdate(20L)).thenReturn(Optional.of(company));
        when(companies.findById(20L)).thenReturn(Optional.of(company));
        when(jobs.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
        when(companies.findAll(any(org.springframework.data.domain.Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(company)));

        FormSnapshot form = forms.save(FormSnapshot.builder().id(31L).companyId(20L).isTemplate(true)
                .name("Standard").publishedVersion(3).build());
        versions.save(FormVersionSnapshot.builder().id(41L).formId(form.getId()).versionNumber(3)
                .status(JobFormVersionStatus.PUBLISHED).schemaJson("[]").build());

        assertThat(forms.findByCompanyIdAndJobIdIsNull(20L)).hasSize(1);
        assertThat(company.getHiringTemplates()).containsKey("forms");
        assertThat(mapper.valueToTree(company.getHiringTemplates()).path("forms").get(0)
                .path("versions").get(0).path("id").asLong()).isEqualTo(41L);
        verify(companies, atLeastOnce()).save(company);
    }
}
