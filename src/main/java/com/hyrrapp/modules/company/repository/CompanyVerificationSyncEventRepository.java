package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyVerificationSyncEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyVerificationSyncEventRepository extends JpaRepository<CompanyVerificationSyncEvent, Long> {

    List<CompanyVerificationSyncEvent> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    List<CompanyVerificationSyncEvent> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Optional<CompanyVerificationSyncEvent> findByIdempotencyKey(String idempotencyKey);

    Optional<CompanyVerificationSyncEvent> findByEventId(String eventId);

    boolean existsByEventId(String eventId);

    Optional<CompanyVerificationSyncEvent> findTopByCaseIdOrderByCreatedAtDesc(Long caseId);

    Optional<CompanyVerificationSyncEvent> findTopByCompanyIdOrderByCreatedAtDesc(Long companyId);

    @Modifying
    @Query("DELETE FROM CompanyVerificationSyncEvent e WHERE e.syncStatus IN ('SUCCESS', 'DRIFT_REPAIRED', 'COMPLETED', 'DISCARDED') AND e.createdAt < :cutoff")
    int deleteProcessedEventsBefore(@Param("cutoff") LocalDateTime cutoff);
}
