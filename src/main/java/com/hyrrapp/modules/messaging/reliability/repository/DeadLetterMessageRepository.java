package com.hyrrapp.modules.messaging.reliability.repository;

import com.hyrrapp.modules.messaging.reliability.entity.DeadLetterMessageEntity;
import com.hyrrapp.modules.messaging.reliability.enums.DeadLetterStatus;
import com.hyrrapp.modules.messaging.reliability.enums.FailureCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface DeadLetterMessageRepository extends JpaRepository<DeadLetterMessageEntity, Long> {

    Optional<DeadLetterMessageEntity> findByDlqId(String dlqId);

    Optional<DeadLetterMessageEntity> findByEventId(String eventId);

    boolean existsByEventId(String eventId);

    long countByStatus(DeadLetterStatus status);

    long countByFailureCategory(FailureCategory category);

    @Query("SELECT d FROM DeadLetterMessageEntity d WHERE " +
           "(:status IS NULL OR d.status = :status) AND " +
           "(:failureCategory IS NULL OR d.failureCategory = :failureCategory) AND " +
           "(:consumerName IS NULL OR LOWER(d.consumerName) LIKE LOWER(CONCAT('%', :consumerName, '%'))) AND " +
           "(:eventType IS NULL OR LOWER(d.eventType) LIKE LOWER(CONCAT('%', :eventType, '%'))) AND " +
           "(:tenantId IS NULL OR d.tenantId = :tenantId)")
    Page<DeadLetterMessageEntity> searchDeadLetters(
            @Param("status") DeadLetterStatus status,
            @Param("failureCategory") FailureCategory failureCategory,
            @Param("consumerName") String consumerName,
            @Param("eventType") String eventType,
            @Param("tenantId") String tenantId,
            Pageable pageable);
}
