package com.hyrrapp.modules.search.saved.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.entity.NotificationType;
import com.hyrrapp.modules.notification.entity.RelatedResourceType;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.JobSearchResultDto;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.modules.search.saved.entity.SavedSearch;
import com.hyrrapp.modules.search.saved.entity.SearchAlertDelivery;
import com.hyrrapp.modules.search.saved.entity.SearchAlertExecutionHistory;
import com.hyrrapp.modules.search.saved.repository.SavedSearchRepository;
import com.hyrrapp.modules.search.saved.repository.SearchAlertDeliveryRepository;
import com.hyrrapp.modules.search.saved.repository.SearchAlertExecutionHistoryRepository;
import com.hyrrapp.modules.search.saved.service.SavedSearchService;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
public class SavedSearchServiceImpl implements SavedSearchService {

    private final SavedSearchRepository savedSearchRepository;
    private final SearchAlertDeliveryRepository deliveryRepository;
    private final SearchAlertExecutionHistoryRepository historyRepository;
    private final CandidateSearchService candidateSearchService;

    @Autowired(required = false)
    private NotificationService notificationService;

    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String LOCK_PREFIX = "husp:alert:lock:";
    private static final Duration LOCK_TTL = Duration.ofMinutes(5);

    private Long requireUserId(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to manage saved searches.");
        }
        return principal.getId();
    }

    private Long resolveTenantId(UserPrincipal principal) {
        return 0L;
    }

    @Override
    @Transactional
    public SavedSearchDto createSavedSearch(UserPrincipal principal, CreateSavedSearchRequest request) {
        Long userId = requireUserId(principal);
        Long tenantId = resolveTenantId(principal);

        if (request == null || request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Search name is required");
        }

        String jsonDef = toJson(request.getCriteria() != null ? request.getCriteria() : new SavedSearchCriteriaDto());
        String frequency = (request.getAlertFrequency() != null && !request.getAlertFrequency().isBlank())
                ? request.getAlertFrequency().toUpperCase(Locale.ROOT) : "DAILY";
        boolean alertEnabled = Boolean.TRUE.equals(request.getAlertEnabled());

        LocalDateTime now = LocalDateTime.now();
        LocalDateTime nextExec = alertEnabled ? calculateNextExecution(frequency, now) : null;

        SavedSearch entity = SavedSearch.builder()
                .searchId("ss_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .name(request.getName().trim())
                .description(request.getDescription())
                .domain(request.getDomain() != null ? request.getDomain().toUpperCase(Locale.ROOT) : "JOB")
                .ownerUserId(userId)
                .tenantId(tenantId)
                .queryText(request.getQueryText())
                .queryDefinitionJson(jsonDef)
                .schemaVersion(1)
                .alertEnabled(alertEnabled)
                .alertFrequency(frequency)
                .notificationChannel(request.getNotificationChannel() != null ? request.getNotificationChannel() : "IN_APP_AND_EMAIL")
                .status("ACTIVE")
                .nextExecutionAt(nextExec)
                .lastResultCount(0)
                .lastNewResultCount(0)
                .executionCount(0)
                .build();

        SavedSearch saved = savedSearchRepository.save(entity);
        log.info("Created saved search [{}] for user [{}]", saved.getSearchId(), userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SavedSearchDto> listSavedSearches(UserPrincipal principal, String domain, Boolean alertEnabled, Pageable pageable) {
        Long userId = requireUserId(principal);
        Page<SavedSearch> page;

        if (domain != null && !domain.isBlank() && alertEnabled != null) {
            page = savedSearchRepository.findByOwnerUserIdAndDomainAndAlertEnabled(userId, domain.toUpperCase(Locale.ROOT), alertEnabled, pageable);
        } else if (domain != null && !domain.isBlank()) {
            page = savedSearchRepository.findByOwnerUserIdAndDomain(userId, domain.toUpperCase(Locale.ROOT), pageable);
        } else if (alertEnabled != null) {
            page = savedSearchRepository.findByOwnerUserIdAndAlertEnabled(userId, alertEnabled, pageable);
        } else {
            page = savedSearchRepository.findByOwnerUserId(userId, pageable);
        }

        return page.map(this::mapToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public SavedSearchDto getSavedSearch(UserPrincipal principal, String searchId) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found or access denied: " + searchId));
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public SavedSearchDto updateSavedSearch(UserPrincipal principal, String searchId, UpdateSavedSearchRequest request) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName().trim());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getCriteria() != null) {
            entity.setQueryDefinitionJson(toJson(request.getCriteria()));
            if (request.getCriteria().getQuery() != null) {
                entity.setQueryText(request.getCriteria().getQuery());
            }
        }

        SavedSearch saved = savedSearchRepository.save(entity);
        log.info("Updated saved search [{}] for user [{}]", searchId, userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public SavedSearchDto duplicateSavedSearch(UserPrincipal principal, String searchId, String newName) {
        Long userId = requireUserId(principal);
        SavedSearch source = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        String targetName = (newName != null && !newName.isBlank()) ? newName.trim() : source.getName() + " (Copy)";

        SavedSearch copy = SavedSearch.builder()
                .searchId("ss_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .name(targetName)
                .description(source.getDescription())
                .domain(source.getDomain())
                .ownerUserId(userId)
                .tenantId(source.getTenantId())
                .queryText(source.getQueryText())
                .queryDefinitionJson(source.getQueryDefinitionJson())
                .schemaVersion(source.getSchemaVersion())
                .alertEnabled(source.getAlertEnabled())
                .alertFrequency(source.getAlertFrequency())
                .notificationChannel(source.getNotificationChannel())
                .status("ACTIVE")
                .nextExecutionAt(source.getAlertEnabled() ? calculateNextExecution(source.getAlertFrequency(), LocalDateTime.now()) : null)
                .lastResultCount(0)
                .lastNewResultCount(0)
                .executionCount(0)
                .build();

        SavedSearch saved = savedSearchRepository.save(copy);
        log.info("Duplicated saved search [{}] into new search [{}] for user [{}]", searchId, saved.getSearchId(), userId);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public void deleteSavedSearch(UserPrincipal principal, String searchId) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        deliveryRepository.deleteBySavedSearchId(entity.getId());
        historyRepository.deleteBySavedSearchId(entity.getId());
        savedSearchRepository.delete(entity);
        log.info("Deleted saved search [{}] and cleaned up delivery ledger for user [{}]", searchId, userId);
    }

    @Override
    @Transactional
    public SavedSearchExecutionResultDto executeSavedSearch(UserPrincipal principal, String searchId, Pageable pageable) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        SavedSearchCriteriaDto criteria = fromJson(entity.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
        String q = criteria.getQuery() != null ? criteria.getQuery() : (entity.getQueryText() != null ? entity.getQueryText() : "");
        String domain = criteria.getDomain() != null ? criteria.getDomain() : entity.getDomain();

        int pageNum = pageable != null ? pageable.getPageNumber() : 0;
        int pageSize = pageable != null ? pageable.getPageSize() : 20;

        CandidateSearchResponse res = candidateSearchService.search(
                q,
                domain,
                pageNum,
                pageSize,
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

        int totalMatches = (int) res.getTotalCount();
        entity.setLastExecutedAt(LocalDateTime.now());
        entity.setExecutionCount(entity.getExecutionCount() + 1);
        entity.setLastResultCount(totalMatches);
        savedSearchRepository.save(entity);

        List<?> results = Collections.emptyList();
        if (res.getCategories() != null) {
            if (res.getCategories().containsKey("jobs") && res.getCategories().get("jobs").getItems() != null) {
                results = res.getCategories().get("jobs").getItems();
            } else if (res.getCategories().containsKey("candidates") && res.getCategories().get("candidates").getItems() != null) {
                results = res.getCategories().get("candidates").getItems();
            }
        }

        return SavedSearchExecutionResultDto.builder()
                .searchId(searchId)
                .name(entity.getName())
                .domain(entity.getDomain())
                .executedQuery(q)
                .totalMatches(totalMatches)
                .page(pageNum)
                .size(pageSize)
                .results(results != null ? results : Collections.emptyList())
                .executedAt(LocalDateTime.now())
                .personalized(true)
                .build();
    }

    @Override
    @Transactional
    public SavedSearchDto updateAlertConfig(UserPrincipal principal, String searchId, UpdateSearchAlertRequest request) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        if (request.getAlertEnabled() != null) {
            entity.setAlertEnabled(request.getAlertEnabled());
        }
        if (request.getAlertFrequency() != null && !request.getAlertFrequency().isBlank()) {
            entity.setAlertFrequency(request.getAlertFrequency().toUpperCase(Locale.ROOT));
        }
        if (request.getNotificationChannel() != null && !request.getNotificationChannel().isBlank()) {
            entity.setNotificationChannel(request.getNotificationChannel().toUpperCase(Locale.ROOT));
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus().toUpperCase(Locale.ROOT));
        }

        if (entity.getAlertEnabled() && !"DISABLED".equalsIgnoreCase(entity.getStatus())) {
            entity.setNextExecutionAt(calculateNextExecution(entity.getAlertFrequency(), LocalDateTime.now()));
        } else {
            entity.setNextExecutionAt(null);
        }

        SavedSearch saved = savedSearchRepository.save(entity);
        log.info("Updated alert config for saved search [{}] (enabled={}, freq={})", searchId, saved.getAlertEnabled(), saved.getAlertFrequency());
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<AlertExecutionHistoryDto> getExecutionHistory(UserPrincipal principal, String searchId, Pageable pageable) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        Page<SearchAlertExecutionHistory> page = historyRepository.findBySavedSearchIdOrderByStartedAtDesc(entity.getId(), pageable);
        return page.map(h -> AlertExecutionHistoryDto.builder()
                .id(h.getId())
                .executionId(h.getExecutionId())
                .searchId(searchId)
                .startedAt(h.getStartedAt())
                .completedAt(h.getCompletedAt())
                .status(h.getStatus())
                .totalMatches(h.getTotalMatches())
                .newMatchesCount(h.getNewMatchesCount())
                .notificationStatus(h.getNotificationStatus())
                .failureReason(h.getFailureReason())
                .build());
    }

    @Override
    @Transactional
    public AlertEvaluationResultDto evaluateAlertNow(UserPrincipal principal, String searchId) {
        Long userId = requireUserId(principal);
        SavedSearch entity = savedSearchRepository.findBySearchIdAndOwnerUserId(searchId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Saved search not found: " + searchId));

        return executeAlertEvaluation(entity);
    }

    @Override
    public int evaluateAllDueAlerts() {
        LocalDateTime now = LocalDateTime.now();
        List<SavedSearch> due = savedSearchRepository.findDueAlerts(now, PageRequest.of(0, 50));
        if (due.isEmpty()) {
            return 0;
        }

        int count = 0;
        for (SavedSearch search : due) {
            String lockKey = LOCK_PREFIX + search.getId();
            boolean acquired = tryAcquireLock(lockKey);
            if (!acquired) {
                log.debug("Skipping alert [{}], lock already held by another cluster worker", search.getSearchId());
                continue;
            }

            try {
                executeAlertEvaluation(search);
                count++;
            } catch (Exception ex) {
                log.error("Failed to evaluate automated alert [{}]: {}", search.getSearchId(), ex.getMessage(), ex);
            } finally {
                releaseLock(lockKey);
            }
        }
        return count;
    }

    private AlertEvaluationResultDto executeAlertEvaluation(SavedSearch search) {
        String execId = "exec_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        LocalDateTime startedAt = LocalDateTime.now();

        SearchAlertExecutionHistory history = SearchAlertExecutionHistory.builder()
                .executionId(execId)
                .savedSearchId(search.getId())
                .userId(search.getOwnerUserId())
                .startedAt(startedAt)
                .status("RUNNING")
                .totalMatches(0)
                .newMatchesCount(0)
                .notificationStatus("NOT_SENT")
                .build();
        history = historyRepository.save(history);

        try {
            SavedSearchCriteriaDto criteria = fromJson(search.getQueryDefinitionJson(), SavedSearchCriteriaDto.class);
            String q = criteria.getQuery() != null ? criteria.getQuery() : (search.getQueryText() != null ? search.getQueryText() : "");

            CandidateSearchResponse res = candidateSearchService.search(
                    q,
                    search.getDomain(),
                    0,
                    50,
                    "recent",
                    criteria.getLocation(),
                    criteria.getExperience(),
                    criteria.getEmploymentType(),
                    criteria.getWorkMode(),
                    null,
                    null,
                    criteria.getCompany(),
                    null
            );

            int totalMatches = (int) res.getTotalCount();
            Set<String> alreadyDelivered = deliveryRepository.findDeliveredResultIds(search.getId());
            List<String> currentIds = new ArrayList<>();

            if (res.getCategories() != null && res.getCategories().containsKey("jobs") && res.getCategories().get("jobs").getItems() != null) {
                for (Object item : res.getCategories().get("jobs").getItems()) {
                    if (item instanceof JobSearchResultDto j && j.getId() != null) {
                        currentIds.add("job_" + j.getId());
                    } else if (item instanceof Map<?, ?> m && m.get("id") != null) {
                        currentIds.add("job_" + m.get("id"));
                    }
                }
            } else if (res.getCategories() != null && res.getCategories().containsKey("candidates") && res.getCategories().get("candidates").getItems() != null) {
                for (Object item : res.getCategories().get("candidates").getItems()) {
                    if (item instanceof Map<?, ?> m && m.get("id") != null) {
                        currentIds.add("candidate_" + m.get("id"));
                    }
                }
            }

            List<String> newResultIds = new ArrayList<>();
            for (String rid : currentIds) {
                if (!alreadyDelivered.contains(rid)) {
                    newResultIds.add(rid);
                }
            }

            boolean notificationSent = false;
            Long notificationId = null;

            if (!newResultIds.isEmpty()) {
                if (notificationService != null) {
                    try {
                        String title = "New matching results found";
                        String msg = String.format("Your saved search \"%s\" has %d new matching results.", search.getName(), newResultIds.size());
                        var notifRes = notificationService.createNotification(CreateNotificationCommand.builder()
                                .userId(search.getOwnerUserId())
                                .type(NotificationType.JOB_ALERT)
                                .title(title)
                                .message(msg)
                                .relatedResourceType(RelatedResourceType.JOB_ALERT)
                                .relatedResourceId(search.getId())
                                .idempotencyKey("search_alert_" + search.getId() + "_" + execId)
                                .build());
                        if (notifRes != null) {
                            notificationId = notifRes.getId();
                        }
                        notificationSent = true;
                    } catch (Exception ex) {
                        log.warn("Failed to dispatch notification for search alert [{}]: {}", search.getSearchId(), ex.getMessage());
                    }
                }

                // Record deliveries
                LocalDateTime now = LocalDateTime.now();
                for (String rid : newResultIds) {
                    deliveryRepository.save(SearchAlertDelivery.builder()
                            .savedSearchId(search.getId())
                            .resultId(rid)
                            .resultType(search.getDomain())
                            .userId(search.getOwnerUserId())
                            .idempotencyKey(search.getId() + "_" + rid)
                            .deliveredAt(now)
                            .notificationId(notificationId)
                            .build());
                }

                search.setLastNotifiedAt(now);
            }

            LocalDateTime now = LocalDateTime.now();
            search.setLastExecutedAt(now);
            search.setExecutionCount(search.getExecutionCount() + 1);
            search.setLastResultCount(totalMatches);
            search.setLastNewResultCount(newResultIds.size());
            search.setNextExecutionAt(calculateNextExecution(search.getAlertFrequency(), now));
            savedSearchRepository.save(search);

            history.setCompletedAt(now);
            history.setStatus("COMPLETED");
            history.setTotalMatches(totalMatches);
            history.setNewMatchesCount(newResultIds.size());
            history.setNotificationStatus(notificationSent ? "SENT" : (newResultIds.isEmpty() ? "NOT_SENT" : "FAILED"));
            historyRepository.save(history);

            return AlertEvaluationResultDto.builder()
                    .searchId(search.getSearchId())
                    .executionId(execId)
                    .totalMatches(totalMatches)
                    .newlyDetectedMatches(newResultIds.size())
                    .notificationDispatched(notificationSent)
                    .notificationChannel(search.getNotificationChannel())
                    .status("COMPLETED")
                    .message(newResultIds.isEmpty() ? "No new matching results discovered since last execution."
                            : String.format("Discovered %d new matching results; notification dispatched.", newResultIds.size()))
                    .nextExecutionAt(search.getNextExecutionAt())
                    .newlyMatchedResultIds(newResultIds)
                    .build();

        } catch (Exception ex) {
            history.setCompletedAt(LocalDateTime.now());
            history.setStatus("FAILED");
            history.setFailureReason(ex.getMessage());
            historyRepository.save(history);
            throw new RuntimeException("Alert evaluation failed: " + ex.getMessage(), ex);
        }
    }

    private LocalDateTime calculateNextExecution(String frequency, LocalDateTime from) {
        if (frequency == null) return from.plusDays(1);
        return switch (frequency.toUpperCase(Locale.ROOT)) {
            case "EVERY_15_MINUTES" -> from.plusMinutes(15);
            case "HOURLY" -> from.plusHours(1);
            case "WEEKLY" -> from.plusWeeks(1);
            default -> from.plusDays(1); // DAILY
        };
    }

    private boolean tryAcquireLock(String key) {
        if (redisTemplate == null) return true;
        try {
            Boolean success = redisTemplate.opsForValue().setIfAbsent(key, "LOCKED", LOCK_TTL);
            return Boolean.TRUE.equals(success);
        } catch (Exception ex) {
            log.warn("Redis locking unavailable, proceeding in standalone mode: {}", ex.getMessage());
            return true;
        }
    }

    private void releaseLock(String key) {
        if (redisTemplate == null) return;
        try {
            redisTemplate.delete(key);
        } catch (Exception ignored) {}
    }

    private SavedSearchDto mapToDto(SavedSearch s) {
        return SavedSearchDto.builder()
                .id(s.getId())
                .searchId(s.getSearchId())
                .name(s.getName())
                .description(s.getDescription())
                .domain(s.getDomain())
                .ownerUserId(s.getOwnerUserId())
                .tenantId(s.getTenantId())
                .queryText(s.getQueryText())
                .criteria(fromJson(s.getQueryDefinitionJson(), SavedSearchCriteriaDto.class))
                .schemaVersion(s.getSchemaVersion())
                .alertEnabled(Boolean.TRUE.equals(s.getAlertEnabled()))
                .alertFrequency(s.getAlertFrequency())
                .notificationChannel(s.getNotificationChannel())
                .status(s.getStatus())
                .lastExecutedAt(s.getLastExecutedAt())
                .lastNotifiedAt(s.getLastNotifiedAt())
                .nextExecutionAt(s.getNextExecutionAt())
                .lastResultCount(s.getLastResultCount())
                .lastNewResultCount(s.getLastNewResultCount())
                .executionCount(s.getExecutionCount())
                .createdAt(s.getCreatedAt())
                .updatedAt(s.getUpdatedAt())
                .build();
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize criteria: " + e.getMessage(), e);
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
            log.warn("Failed to deserialize JSON [{}]: {}", json, e.getMessage());
            try {
                return clazz.getDeclaredConstructor().newInstance();
            } catch (Exception ignored) {
                return null;
            }
        }
    }
}
