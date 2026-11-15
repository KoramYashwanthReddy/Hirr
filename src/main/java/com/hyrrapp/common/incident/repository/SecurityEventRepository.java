package com.hyrrapp.common.incident.repository;

import com.hyrrapp.common.incident.entity.SecurityEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SecurityEventRepository extends JpaRepository<SecurityEventEntity, Long> {

    Optional<SecurityEventEntity> findByEventId(String eventId);

    List<SecurityEventEntity> findByProcessedFalseOrderByCreatedAtAsc();

    List<SecurityEventEntity> findByDetectionFingerprintOrderByEventTimestampDesc(String detectionFingerprint);

    Page<SecurityEventEntity> findByEventTypeOrderByEventTimestampDesc(String eventType, Pageable pageable);

    Page<SecurityEventEntity> findByCompanyIdOrderByEventTimestampDesc(Long companyId, Pageable pageable);

    long countByProcessedFalse();
}

