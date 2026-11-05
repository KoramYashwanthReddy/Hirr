package com.hyrrapp.modules.search.template.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.history.entity.SearchExecutionHistory;
import com.hyrrapp.modules.search.history.repository.SearchExecutionHistoryRepository;
import com.hyrrapp.modules.search.history.service.SearchHistoryService;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.modules.search.saved.entity.SavedSearch;
import com.hyrrapp.modules.search.saved.repository.SavedSearchRepository;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import com.hyrrapp.modules.search.template.dto.SearchTemplateDtos.*;
import com.hyrrapp.modules.search.template.entity.SearchTemplate;
import com.hyrrapp.modules.search.template.repository.SearchTemplateRepository;
import com.hyrrapp.modules.search.template.service.SearchTemplateService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchTemplateServiceImpl implements SearchTemplateService {

    private final SearchTemplateRepository templateRepository;
    private final CandidateSearchService candidateSearchService;

    @Autowired(required = false)
    private SavedSearchService savedSearchService;

    @Autowired(required = false)
    private SavedSearchRepository savedSearchRepository;

    @Autowired(required = false)
    private SearchExecutionHistoryRepository historyRepository;

    @Autowired(required = false)
    private SearchHistoryService historyService;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String CACHE_PREFIX = "husp:tmpl:";
    private static final Duration CACHE_TTL = Duration.ofMinutes(15);

    private Long requireUserId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to manage search templates.");
        }
        return principal.getId();
    }

    private Long resolveTenantId(UserPrincipal principal) {
        return 0L;
    }

    @Override
    @Transactional
    public SearchTemplateDto createTemplate(UserPrincipal principal, CreateSearchTemplateRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Template name is required.");
        }

        SavedSearchCriteriaDto criteria = request.getCriteria();

        // 1. If source history execution ID provided, import criteria
        if (criteria == null && request.getSourceHistoryExecutionId() != null && historyRepository != null) {
            Optional<SearchExecutionHistory> histOpt = historyRepository.findByExecutionIdAndUserId(request.getSourceHistoryExecutionId(), userId);
            if (histOpt.isPresent()) {
                criteria = fromJson(histOpt.get().getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
            }
        }

        // 2. If source saved search ID provided, import criteria
        if (criteria == null && request.getSourceSavedSearchId() != null && savedSearchRepository != null) {
            Optional<SavedSearch> ssOpt = savedSearchRepository.findBySearchIdAndOwnerUserId(request.getSourceSavedSearchId(), userId);
            if (ssOpt.isPresent()) {
                criteria = fromJson(ssOpt.get().getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
            }
        }

        if (criteria == null) {
            criteria = new SavedSearchCriteriaDto();
        }

        String jsonDef = toJson(criteria);
        String tagsJson = toJson(request.getTags() != null ? request.getTags() : Collections.emptyList());
        String category = (request.getCategory() != null && !request.getCategory().isBlank())
                ? request.getCategory().trim().toUpperCase(Locale.ROOT) : "GENERAL";
        String domain = (request.getDomain() != null && !request.getDomain().isBlank())
                ? request.getDomain().trim().toUpperCase(Locale.ROOT) : "JOB";

        SearchTemplate template = SearchTemplate.builder()
                .templateId("tmpl_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .userId(userId)
                .tenantId(tenantId)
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
    public Page<SearchTemplateDto> listTemplates(
            UserPrincipal principal,
            String category,
            String domain,
            String query,
            Pageable pageable) {

        Long userId = requireUserId(principal);
        String catParam = (category != null && !category.equalsIgnoreCase("ALL")) ? category.trim().toUpperCase(Locale.ROOT) : null;
        String domParam = (domain != null && !domain.equalsIgnoreCase("ALL")) ? domain.trim().toUpperCase(Locale.ROOT) : null;
        String queryParam = (query != null && !query.isBlank()) ? query.trim() : null;

        return templateRepository.searchTemplates(userId, catParam, domParam, queryParam, pageable)
                .map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchTemplateDto getTemplate(UserPrincipal principal, String templateId) {
        Long userId = requireUserId(principal);
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        return mapToDto(template);
    }

    @Override
    @Transactional
    public SearchTemplateDto updateTemplate(UserPrincipal principal, String templateId, UpdateSearchTemplateRequest request) {
        Long userId = requireUserId(principal);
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
        evictCache(userId, templateId);
        log.info("Updated search template [{}] for user [{}]", templateId, userId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public SearchTemplateDto duplicateTemplate(UserPrincipal principal, String templateId, String newName) {
        Long userId = requireUserId(principal);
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
        log.info("Duplicated template [{}] into [{}] for user [{}]", templateId, saved.getTemplateId(), userId);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteTemplate(UserPrincipal principal, String templateId) {
        Long userId = requireUserId(principal);
        templateRepository.deleteByTemplateIdAndUserId(templateId, userId);
        evictCache(userId, templateId);
        log.info("Deleted search template [{}] for user [{}]", templateId, userId);
    }

    @Override
    @Transactional
    public TemplateExecutionResultDto executeTemplate(UserPrincipal principal, String templateId, Pageable pageable) {
        Long userId = requireUserId(principal);
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        SavedSearchCriteriaDto criteria = fromJson(template.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
        String q = criteria.getQuery() != null ? criteria.getQuery() : "";
        String domain = template.getDomain() != null ? template.getDomain() : "JOB";
        int page = pageable != null ? pageable.getPageNumber() : 0;
        int size = pageable != null ? pageable.getPageSize() : 20;

        long startTime = System.currentTimeMillis();
        CandidateSearchResponse response = candidateSearchService.search(
                q,
                domain,
                page,
                size,
                criteria.getSort() != null ? criteria.getSort() : "relevance",
                criteria.getLocation(),
                criteria.getExperience(),
                criteria.getEmploymentType(),
                criteria.getWorkMode(),
                null,
                null,
                criteria.getCompany(),
                null
        );
        long duration = System.currentTimeMillis() - startTime;

        int totalMatches = (int) response.getTotalCount();
        List<?> items = Collections.emptyList();
        if (response.getCategories() != null) {
            String catKey = domain.toLowerCase(Locale.ROOT) + "s";
            CategorySearchResult cat = response.getCategories().get(catKey);
            if (cat != null && cat.getItems() != null) {
                items = cat.getItems();
            } else if (response.getCategories().containsKey("jobs") && response.getCategories().get("jobs").getItems() != null) {
                items = response.getCategories().get("jobs").getItems();
            }
        }

        // Update usage statistics
        LocalDateTime now = LocalDateTime.now();
        template.setUsageCount(template.getUsageCount() + 1);
        template.setLastUsedAt(now);
        templateRepository.save(template);

        // Record execution into history
        String execId = "hx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        if (historyRepository != null) {
            try {
                SearchExecutionHistory history = SearchExecutionHistory.builder()
                        .executionId(execId)
                        .userId(userId)
                        .tenantId(template.getTenantId())
                        .domain(domain)
                        .title("Template: " + template.getName())
                        .queryText(q)
                        .queryDefinitionJson(template.getQueryDefinitionJson())
                        .filtersSummary("Template: " + template.getName())
                        .sortCriteria(criteria.getSort() != null ? criteria.getSort() : "relevance")
                        .status("SUCCESS")
                        .resultCount(totalMatches)
                        .durationMs(duration)
                        .source("TEMPLATE_EXECUTION")
                        .schemaVersion(template.getSchemaVersion())
                        .executedAt(now)
                        .build();
                historyRepository.save(history);
            } catch (Exception ex) {
                log.warn("Non-fatal history logging error for template execution: {}", ex.getMessage());
            }
        }

        return TemplateExecutionResultDto.builder()
                .templateId(template.getTemplateId())
                .templateName(template.getName())
                .domain(domain)
                .totalMatches(totalMatches)
                .page(page)
                .size(size)
                .results(items)
                .executionId(execId)
                .executedAt(now)
                .personalized(true)
                .build();
    }

    @Override
    @Transactional
    public SavedSearchDto createSavedSearchFromTemplate(UserPrincipal principal, String templateId, CreateSavedSearchFromTemplateRequest request) {
        Long userId = requireUserId(principal);
        SearchTemplate template = templateRepository.findByTemplateIdAndUserId(templateId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Search template not found: " + templateId));

        if (savedSearchService == null) {
            throw new IllegalStateException("SavedSearchService is not available in current application context.");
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

        log.info("Creating saved search from template [{}] for user [{}]", templateId, userId);
        return savedSearchService.createSavedSearch(principal, savedReq);
    }

    @Override
    public TemplateValidationResultDto validateTemplate(UserPrincipal principal, String templateId) {
        Long userId = requireUserId(principal);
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
        } else {
            if (criteria.getQuery() == null && criteria.getLocation() == null && (criteria.getSkills() == null || criteria.getSkills().isEmpty())) {
                warnings.add("Template specifies no keywords, locations, or skills; it will match all domain records.");
            }
        }

        boolean isValid = errors.isEmpty();
        return TemplateValidationResultDto.builder()
                .valid(isValid)
                .schemaVersion(template.getSchemaVersion())
                .backwardCompatible(template.getSchemaVersion() <= 1)
                .warnings(warnings)
                .errors(errors)
                .build();
    }

    private void evictCache(Long userId, String templateId) {
        if (redisTemplate != null) {
            try {
                redisTemplate.delete(CACHE_PREFIX + userId + ":" + templateId);
            } catch (Exception ex) {
                log.debug("Redis cache eviction skipped: {}", ex.getMessage());
            }
        }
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
            log.warn("Failed to serialize to JSON: {}", e.getMessage());
            return "{}";
        }
    }

    private <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception e) {
                return null;
            }
        }
        try {
            return objectMapper.readValue(json, clazz);
        } catch (Exception e) {
            log.warn("Failed to deserialize JSON to {}: {}", clazz.getSimpleName(), e.getMessage());
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception ex) {
                return null;
            }
        }
    }
}

