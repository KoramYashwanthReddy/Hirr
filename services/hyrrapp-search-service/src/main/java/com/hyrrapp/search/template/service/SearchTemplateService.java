package com.hyrrapp.search.template.service;

import com.hyrrapp.search.saved.dto.SavedSearchDtos.SavedSearchDto;
import com.hyrrapp.search.template.dto.SearchTemplateDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SearchTemplateService {

    SearchTemplateDto createTemplate(Long userId, Long tenantId, CreateSearchTemplateRequest request);

    Page<SearchTemplateDto> listTemplates(
            Long userId,
            String category,
            String domain,
            String query,
            Pageable pageable
    );

    SearchTemplateDto getTemplate(Long userId, String templateId);

    SearchTemplateDto updateTemplate(Long userId, String templateId, UpdateSearchTemplateRequest request);

    SearchTemplateDto duplicateTemplate(Long userId, String templateId, String newName);

    void deleteTemplate(Long userId, String templateId);

    TemplateExecutionResultDto executeTemplate(Long userId, String templateId, Pageable pageable);

    SavedSearchDto createSavedSearchFromTemplate(Long userId, String templateId, CreateSavedSearchFromTemplateRequest request);

    TemplateValidationResultDto validateTemplate(Long userId, String templateId);
}

