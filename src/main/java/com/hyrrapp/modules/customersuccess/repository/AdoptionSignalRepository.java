package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.AdoptionSignalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface AdoptionSignalRepository extends JpaRepository<AdoptionSignalEntity, Long> {

    Optional<AdoptionSignalEntity> findBySignalId(String signalId);

    boolean existsByIdempotencyKey(String idempotencyKey);

    List<AdoptionSignalEntity> findByCompanyIdOrderByOccurredAtDesc(Long companyId);

    List<AdoptionSignalEntity> findByCompanyIdAndSignalKeyOrderByOccurredAtDesc(Long companyId, String signalKey);

    List<AdoptionSignalEntity> findByCompanyIdAndOccurredAtAfterOrderByOccurredAtDesc(Long companyId, LocalDateTime after);

    @Query("SELECT COUNT(s) FROM AdoptionSignalEntity s WHERE s.companyId = :companyId AND s.signalKey = :signalKey AND s.occurredAt >= :since")
    long countSignalOccurrences(@Param("companyId") Long companyId, @Param("signalKey") String signalKey, @Param("since") LocalDateTime since);

    @Query("SELECT COALESCE(SUM(s.valueNumeric), 0.0) FROM AdoptionSignalEntity s WHERE s.companyId = :companyId AND s.signalKey = :signalKey AND s.occurredAt >= :since")
    double sumSignalValue(@Param("companyId") Long companyId, @Param("signalKey") String signalKey, @Param("since") LocalDateTime since);
}

