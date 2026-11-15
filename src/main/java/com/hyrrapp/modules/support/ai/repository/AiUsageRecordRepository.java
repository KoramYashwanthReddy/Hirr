package com.hyrrapp.modules.support.ai.repository;

import com.hyrrapp.modules.support.ai.entity.AiUsageRecordEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiUsageRecordRepository extends JpaRepository<AiUsageRecordEntity, Long> {
    Optional<AiUsageRecordEntity> findByRequestId(String requestId);
    Page<AiUsageRecordEntity> findByExecutionStatus(String executionStatus, Pageable pageable);
    Page<AiUsageRecordEntity> findByOperationType(String operationType, Pageable pageable);
    Page<AiUsageRecordEntity> findByRequesterUserId(String requesterUserId, Pageable pageable);
    List<AiUsageRecordEntity> findTop50ByOrderByCreatedAtDesc();

    long countByExecutionStatus(String executionStatus);

    @Query("SELECT r.executionStatus, COUNT(r) FROM AiUsageRecordEntity r GROUP BY r.executionStatus")
    List<Object[]> countByStatusGrouped();

    @Query("SELECT r.operationType, COUNT(r) FROM AiUsageRecordEntity r GROUP BY r.operationType")
    List<Object[]> countByOperationTypeGrouped();

    @Query("SELECT r.providerId, COUNT(r) FROM AiUsageRecordEntity r GROUP BY r.providerId")
    List<Object[]> countByProviderGrouped();

    @Query("SELECT COALESCE(SUM(r.totalTokens), 0) FROM AiUsageRecordEntity r WHERE r.executionStatus = 'SUCCESS'")
    Long sumTotalTokens();

    @Query("SELECT COALESCE(AVG(r.durationMs), 0.0) FROM AiUsageRecordEntity r WHERE r.executionStatus = 'SUCCESS'")
    Double averageDurationMs();
}

