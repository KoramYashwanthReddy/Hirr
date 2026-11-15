package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.ProactiveRecommendationEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ProactiveRecommendationRepository extends JpaRepository<ProactiveRecommendationEntity, Long> {

    Optional<ProactiveRecommendationEntity> findByRecommendationId(String recommendationId);

    List<ProactiveRecommendationEntity> findByCompanyIdOrderByDetectionDateDesc(Long companyId);

    Optional<ProactiveRecommendationEntity> findFirstByCompanyIdAndRuleKeyAndStatusIn(Long companyId, String ruleKey, List<String> statuses);

    @Query("SELECT r FROM ProactiveRecommendationEntity r WHERE " +
           "(:query IS NULL OR :query = '' OR LOWER(r.explanation) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.recommendedAction) LIKE LOWER(CONCAT('%', :query, '%')) OR " +
           " LOWER(r.recommendationId) LIKE LOWER(CONCAT('%', :query, '%'))) AND " +
           "(:status IS NULL OR :status = '' OR r.status = :status) AND " +
           "(:severity IS NULL OR :severity = '' OR r.severity = :severity) AND " +
           "(:companyId IS NULL OR r.companyId = :companyId) AND " +
           "(:ownerId IS NULL OR r.assignedOwnerId = :ownerId)")
    Page<ProactiveRecommendationEntity> searchRecommendations(
            @Param("query") String query,
            @Param("status") String status,
            @Param("severity") String severity,
            @Param("companyId") Long companyId,
            @Param("ownerId") Long ownerId,
            Pageable pageable);

    long countByStatus(String status);

    long countBySeverityAndStatus(String severity, String status);

    long countByAssignedOwnerIdIsNullAndStatus(String status);

    List<ProactiveRecommendationEntity> findTop10ByStatusOrderByDetectionDateDesc(String status);
}

