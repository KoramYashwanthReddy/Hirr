package com.hyrrapp.modules.recommendation.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.recommendation.dto.response.RecommendationHistoryDto;
import com.hyrrapp.modules.recommendation.entity.RecommendationHistory;
import com.hyrrapp.modules.recommendation.enums.RecommendationCategory;
import com.hyrrapp.modules.recommendation.repository.RecommendationHistoryRepository;
import com.hyrrapp.modules.recommendation.security.RecommendationSecurityValidator;
import com.hyrrapp.modules.recommendation.service.RecommendationHistoryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendationHistoryServiceImpl implements RecommendationHistoryService {

    private final RecommendationHistoryRepository historyRepository;
    private final RecommendationSecurityValidator securityValidator;

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_RETENTION_DAYS = 90;

    @Override
    @Transactional
    public void recordHistory(
            Long userId,
            RecommendationCategory category,
            Long targetId,
            Double matchScore,
            String algorithmVersion,
            String trackingId,
            Long companyId,
            int retentionDays
    ) {
        if (userId == null || category == null || targetId == null) {
            log.debug("Skipping history recording due to null required parameters");
            return;
        }

        int days = retentionDays > 0 ? retentionDays : DEFAULT_RETENTION_DAYS;
        LocalDateTime now = LocalDateTime.now();

        RecommendationHistory entity = RecommendationHistory.builder()
                .userId(userId)
                .category(category)
                .targetId(targetId)
                .matchScore(matchScore != null ? matchScore : 0.0)
                .algorithmVersion(algorithmVersion != null ? algorithmVersion : "v1.0-hybrid")
                .trackingId(trackingId)
                .companyId(companyId)
                .expiresAt(now.plusDays(days))
                .build();

        historyRepository.save(entity);
    }

    @Override
    @Transactional
    public void recordBulkHistory(
            Long userId,
            RecommendationCategory category,
            List<HistoryItem> items,
            String algorithmVersion,
            String trackingId,
            Long companyId,
            int retentionDays
    ) {
        if (userId == null || category == null || items == null || items.isEmpty()) {
            return;
        }

        int days = retentionDays > 0 ? retentionDays : DEFAULT_RETENTION_DAYS;
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiresAt = now.plusDays(days);
        String version = algorithmVersion != null ? algorithmVersion : "v1.0-hybrid";

        List<RecommendationHistory> batch = new ArrayList<>(items.size());
        for (HistoryItem item : items) {
            if (item != null && item.targetId() != null) {
                batch.add(RecommendationHistory.builder()
                        .userId(userId)
                        .category(category)
                        .targetId(item.targetId())
                        .matchScore(item.matchScore() != null ? item.matchScore() : 0.0)
                        .algorithmVersion(version)
                        .trackingId(trackingId)
                        .companyId(companyId)
                        .expiresAt(expiresAt)
                        .build());
            }
        }

        if (!batch.isEmpty()) {
            historyRepository.saveAll(batch);
            log.debug("Recorded {} recommendation history items for user #{}", batch.size(), userId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RecommendationHistoryDto> getUserHistory(
            UserPrincipal principal,
            RecommendationCategory category,
            Pageable pageable
    ) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access recommendation history");
        }
        securityValidator.assertUserNotAdmin(principal);

        Pageable boundedPageable = pageable;
        if (pageable.getPageSize() > MAX_PAGE_SIZE) {
            boundedPageable = PageRequest.of(pageable.getPageNumber(), MAX_PAGE_SIZE, pageable.getSort());
        }

        Long userId = principal.getId();
        Page<RecommendationHistory> page;
        if (category != null) {
            securityValidator.assertCategoryPermittedForRole(category, principal);
            page = historyRepository.findByUserIdAndCategoryOrderByCreatedAtDesc(userId, category, boundedPageable);
        } else {
            page = historyRepository.findByUserIdOrderByCreatedAtDesc(userId, boundedPageable);
        }

        return page.map(this::mapToDto);
    }

    @Override
    @Transactional
    public int purgeExpiredHistory(LocalDateTime cutoff) {
        LocalDateTime effectiveCutoff = cutoff != null ? cutoff : LocalDateTime.now();
        int deleted = historyRepository.deleteExpiredHistory(effectiveCutoff);
        log.info("Purged {} expired recommendation history entries older than {}", deleted, effectiveCutoff);
        return deleted;
    }

    private RecommendationHistoryDto mapToDto(RecommendationHistory entity) {
        return RecommendationHistoryDto.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .category(entity.getCategory())
                .targetId(entity.getTargetId())
                .matchScore(entity.getMatchScore())
                .algorithmVersion(entity.getAlgorithmVersion())
                .trackingId(entity.getTrackingId())
                .companyId(entity.getCompanyId())
                .createdAt(entity.getCreatedAt())
                .expiresAt(entity.getExpiresAt())
                .build();
    }
}
