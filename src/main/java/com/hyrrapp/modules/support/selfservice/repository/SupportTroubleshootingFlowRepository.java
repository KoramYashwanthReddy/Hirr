package com.hyrrapp.modules.support.selfservice.repository;

import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingFlowEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingFlowRepository extends JpaRepository<SupportTroubleshootingFlowEntity, Long> {

    Optional<SupportTroubleshootingFlowEntity> findByFlowId(String flowId);

    boolean existsByFlowId(String flowId);

    List<SupportTroubleshootingFlowEntity> findByLifecycleState(String lifecycleState);

    @Query("SELECT f FROM SupportTroubleshootingFlowEntity f WHERE f.lifecycleState = 'PUBLISHED' " +
           "AND (:context IS NULL OR f.applicableContext = :context) " +
           "AND (:issueType IS NULL OR f.issueType = :issueType) " +
           "ORDER BY f.title ASC")
    List<SupportTroubleshootingFlowEntity> findEligiblePublishedFlows(
            @Param("context") String context,
            @Param("issueType") String issueType);

    @Query("SELECT f FROM SupportTroubleshootingFlowEntity f WHERE " +
           "(:query IS NULL OR LOWER(f.title) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(f.flowId) LIKE LOWER(CONCAT('%', :query, '%'))) " +
           "AND (:lifecycleState IS NULL OR f.lifecycleState = :lifecycleState) " +
           "AND (:context IS NULL OR f.applicableContext = :context) " +
           "ORDER BY f.updatedAt DESC")
    Page<SupportTroubleshootingFlowEntity> searchAdminFlows(
            @Param("query") String query,
            @Param("lifecycleState") String lifecycleState,
            @Param("context") String context,
            Pageable pageable);

    long countByLifecycleState(String lifecycleState);
}

