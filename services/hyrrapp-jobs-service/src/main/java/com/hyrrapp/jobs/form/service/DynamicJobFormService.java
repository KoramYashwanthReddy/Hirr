package com.hyrrapp.jobs.form.service;

import com.hyrrapp.jobs.form.dto.*;

import java.util.List;
import java.util.Map;

/**
 * Service contract for the Dynamic Job Form Engine.
 * Supports configurable application forms, reusable templates, versioned published schemas,
 * and safe candidate answer validation.
 */
public interface DynamicJobFormService {

    JobFormDto createForm(Long companyId, Long jobId, JobFormDto dto, String username);

    JobFormDto getForm(Long companyId, Long formId);

    JobFormDto getFormForJob(Long companyId, Long jobId);

    JobFormDto updateDraftForm(Long companyId, Long formId, List<JobFormFieldDto> fields, String username);

    JobFormVersionDto publishForm(Long companyId, Long formId, String username);

    List<JobFormVersionDto> getFormVersions(Long companyId, Long formId);

    JobFormVersionDto getFormVersion(Long companyId, Long formId, Integer versionNumber);

    JobFormVersionDto getPublishedVersionForJob(Long jobId);

    JobFormVersionDto getFormVersionById(Long versionId);

    List<JobFormDto> getAvailableTemplates(Long companyId);

    JobFormDto createFormFromTemplate(Long companyId, Long jobId, Long templateId, String formName, String username);

    JobFormValidationResultDto validateSubmission(Long jobId, Long formVersionId, Map<String, Object> answers);
}
