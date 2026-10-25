package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.ApiIdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Optional;

@Repository
public interface ApiIdempotencyRecordRepository extends JpaRepository<ApiIdempotencyRecord, Long> {

    Optional<ApiIdempotencyRecord> findByIdempotencyKeyAndOperationTypeAndActorEmail(
            String idempotencyKey, String operationType, String actorEmail);

    void deleteByExpiresAtLessThanEqual(LocalDateTime cutoff);
}
