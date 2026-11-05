package com.hyrrapp.modules.search.template.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchDto;
import com.hyrrapp.modules.search.template.dto.SearchTemplateDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SearchTemplateService {

    SearchTemplateDto createTemplate(UserPrincipal principal, CreateSearchTemplateRequest request);

    Page<SearchTemplateDto> listTemplates(
            UserPrincipal principal,
            String category,
            String domain,
            String query,
            Pageable pageable
    );

    SearchTemplateDto getTemplate(UserPrincipal principal, String templateId);

    SearchTemplateDto updateTemplate(UserPrincipal principal, String templateId, UpdateSearchTemplateRequest request);

    SearchTemplateDto duplicateTemplate(UserPrincipal principal, String templateId, String newName);

    void deleteTemplate(UserPrincipal principal, String templateId);

    TemplateExecutionResultDto executeTemplate(UserPrincipal principal, String templateId, Pageable pageable);

    SavedSearchDto createSavedSearchFromTemplate(UserPrincipal principal, String templateId, CreateSavedSearchFromTemplateRequest request);

    TemplateValidationResultDto validateTemplate(UserPrincipal principal, String templateId);
}

