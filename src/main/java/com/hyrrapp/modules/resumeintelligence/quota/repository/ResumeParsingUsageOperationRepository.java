package com.hyrrapp.modules.resumeintelligence.quota.repository;

import com.hyrrapp.modules.resumeintelligence.quota.entity.ResumeParsingUsageOperationEntity;
import com.hyrrapp.modules.resumeintelligence.quota.enums.ParsingQuotaStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ResumeParsingUsageOperationRepository extends JpaRepository<ResumeParsingUsageOperationEntity, Long> {

    Optional<ResumeParsingUsageOperationEntity> findByIdempotencyKey(String idempotencyKey);

    Optional<ResumeParsingUsageOperationEntity> findByJobKey(String jobKey);

    List<ResumeParsingUsageOperationEntity> findByLedgerIdOrderByCreatedAtAsc(Long ledgerId);

    Page<ResumeParsingUsageOperationEntity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<ResumeParsingUsageOperationEntity> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndStatus(Long userId, ParsingQuotaStatus status);
}

