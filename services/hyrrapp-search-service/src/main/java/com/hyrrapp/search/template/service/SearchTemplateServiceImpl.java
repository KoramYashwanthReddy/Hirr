package com.hyrrapp.search.template.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.search.saved.service.SavedSearchService;
import com.hyrrapp.search.template.dto.SearchTemplateDtos.*;
import com.hyrrapp.search.template.model.SearchTemplate;
import com.hyrrapp.search.template.repository.SearchTemplateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchTemplateServiceImpl implements SearchTemplateService {

    private final SearchTemplateRepository templateRepository;

    @Autowired(required = false)
    private SavedSearchService savedSearchService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public SearchTemplateDto createTemplate(Long userId, Long tenantId, CreateSearchTemplateRequest request) {
        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Template name is required.");
        }

        SavedSearchCriteriaDto criteria = request.getCriteria() != null ? request.getCriteria() : new SavedSearchCriteriaDto();
        String jsonDef = toJson(criteria);
        String tagsJson = toJson(request.getTags() != null ? request.getTags() : Collections.emptyList());
        String category = (request.getCategory() != null && !request.getCategory().isBlank())
                ? request.getCategory().trim().toUpperCase(Locale.ROOT) : "GENERAL";
        String domain = (request.getDomain() != null && !request.getDomain().isBlank())
                ? request.getDomain().trim().toUpperCase(Locale.ROOT) : "JOB";

        SearchTemplate template = SearchTemplate.builder()
                .templateId("tmpl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .tenantId(tenantId != null ? tenantId : 0L)
                .name(request.getName().trim())
                .description(request.getDescription())
                .category(category)
                .tagsJson(tagsJson)
                .domain(domain)
                .queryDefinitionJson(jsonDef)
                .schemaVersion(1)
                .usageCount(0)
                .build();

        SearchTemplate saved = templateRepository.save(template);
        log.info("Created search template [{}] for user [{}]", saved.getTemplateId(), userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SearchTemplateDto> listTemplates(Long userId, String category, String domain, String query, Pageable pageable) {
        String catParam = (category != null && !category.equalsIgnoreCase("ALL")) ? category.trim().toUpperCase(Locale.ROOT) : null;
        String domParam = (domain != null && !domain.equalsIgnoreCase("ALL")) ? domain.trim().toUpperCase(Locale.ROOT) : null;
        String queryParam = (query != null && !query.isBlank()) ? query.trim() : null;

        return templateRepository.searchTemplates(userId, catParam, domParam, queryParam, pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchTemplateDto getTemplate(Long userId, String templateId) {
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));
        return mapToDto(template);
    }

    @Override
    @Transactional
    public SearchTemplateDto updateTemplate(Long userId, String templateId, UpdateSearchTemplateRequest request) {
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        if (request.getName() != null && !request.getName().isBlank()) {
            template.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            template.setDescription(request.getDescription());
        }
        if (request.getCategory() != null && !request.getCategory().isBlank()) {
            template.setCategory(request.getCategory().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getTags() != null) {
            template.setTagsJson(toJson(request.getTags()));
        }
        if (request.getDomain() != null && !request.getDomain().isBlank()) {
            template.setDomain(request.getDomain().trim().toUpperCase(Locale.ROOT));
        }
        if (request.getCriteria() != null) {
            template.setQueryDefinitionJson(toJson(request.getCriteria()));
        }

        SearchTemplate saved = templateRepository.save(template);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public SearchTemplateDto duplicateTemplate(Long userId, String templateId, String newName) {
        SearchTemplate source = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        String targetName = (newName != null && !newName.isBlank()) ? newName.trim() : source.getName() + " (Copy)";

        SearchTemplate clone = SearchTemplate.builder()
                .templateId("tmpl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .tenantId(source.getTenantId())
                .name(targetName)
                .description(source.getDescription())
                .category(source.getCategory())
                .tagsJson(source.getTagsJson())
                .domain(source.getDomain())
                .queryDefinitionJson(source.getQueryDefinitionJson())
                .schemaVersion(source.getSchemaVersion())
                .usageCount(0)
                .lastUsedAt(null)
                .build();

        SearchTemplate saved = templateRepository.save(clone);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteTemplate(Long userId, String templateId) {
        templateRepository.deleteByTemplateIdAndUserId(templateId, userId);
    }

    @Override
    @Transactional
    public TemplateExecutionResultDto executeTemplate(Long userId, String templateId, Pageable pageable) {
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        LocalDateTime now = LocalDateTime.now();
        template.setUsageCount(template.getUsageCount() + 1);
        template.setLastUsedAt(now);
        templateRepository.save(template);

        String execId = "hx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);

        return TemplateExecutionResultDto.builder()
                .templateId(template.getTemplateId())
                .templateName(template.getName())
                .domain(template.getDomain())
                .totalMatches(0)
                .page(pageable.getPageNumber())
                .size(pageable.getPageSize())
                .results(Collections.emptyList())
                .executionId(execId)
                .executedAt(now)
                .personalized(true)
                .build();
    }

    @Override
    @Transactional
    public SavedSearchDto createSavedSearchFromTemplate(Long userId, String templateId, CreateSavedSearchFromTemplateRequest request) {
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        if (savedSearchService == null) {
            throw new IllegalStateException("SavedSearchService is not available in search-service context.");
        }

        SavedSearchCriteriaDto criteria = fromJson(template.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
        String name = (request != null && request.getName() != null && !request.getName().isBlank())
                ? request.getName().trim() : template.getName();
        String desc = (request != null && request.getDescription() != null)
                ? request.getDescription() : template.getDescription();
        boolean alertEnabled = request == null || request.getAlertEnabled() == null || request.getAlertEnabled();
        String freq = (request != null && request.getAlertFrequency() != null) ? request.getAlertFrequency() : "DAILY";
        String channel = (request != null && request.getNotificationChannel() != null) ? request.getNotificationChannel() : "IN_APP_AND_EMAIL";

        CreateSavedSearchRequest savedReq = CreateSavedSearchRequest.builder()
                .name(name)
                .description(desc)
                .domain(template.getDomain())
                .criteria(criteria)
                .alertEnabled(alertEnabled)
                .alertFrequency(freq)
                .notificationChannel(channel)
                .build();

        com.hyrrapp.search.security.SearchPrincipal principal = com.hyrrapp.search.security.SearchPrincipal.of(userId, "template@hyrrapp.internal", "RECRUITER", template.getTenantId());
        return savedSearchService.createSavedSearch(principal, savedReq);
    }

    @Override
    public TemplateValidationResultDto validateTemplate(Long userId, String templateId) {
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        if (template.getName() == null || template.getName().isBlank()) {
            errors.add("Template name cannot be blank.");
        }

        SavedSearchCriteriaDto criteria = fromJson(template.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
        if (criteria == null) {
            errors.add("Template contains empty or unparseable query definition.");
        }

        return TemplateValidationResultDto.builder()
                .valid(errors.isEmpty())
                .schemaVersion(template.getSchemaVersion())
                .backwardCompatible(template.getSchemaVersion() <= 1)
                .warnings(warnings)
                .errors(errors)
                .build();
    }

    private SearchTemplateDto mapToDto(SearchTemplate entity) {
        List<String> tags = Collections.emptyList();
        if (entity.getTagsJson() != null && !entity.getTagsJson().isBlank()) {
            try {
                tags = objectMapper.readValue(entity.getTagsJson(), new TypeReference<List<String>>() {});
            } catch (Exception ignored) {}
        }

        return SearchTemplateDto.builder()
                .id(entity.getId())
                .templateId(entity.getTemplateId())
                .userId(entity.getUserId())
                .tenantId(entity.getTenantId())
                .name(entity.getName())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .tags(tags)
                .domain(entity.getDomain())
                .criteria(fromJson(entity.getQueryDefinitionJson(), SavedSearchCriteriaDto.class))
                .schemaVersion(entity.getSchemaVersion())
                .usageCount(entity.getUsageCount())
                .lastUsedAt(entity.getLastUsedAt())
                .version(entity.getVersion())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            return "{}";
        }
    }

    private <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) return null;
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            return null;
        }
    }
}

