package com.hyrrapp.modules.email.repository;

import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.time.LocalDateTime;

@Repository
public interface EmailMessageRepository extends JpaRepository<EmailMessage, Long> {

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("UPDATE EmailMessage e SET e.status = com.hyrrapp.modules.email.entity.EmailStatus.FAILED, e.failedAt = :now, e.failureReason = 'WORKER_INTERRUPTED_MAX_ATTEMPTS' WHERE e.status = com.hyrrapp.modules.email.entity.EmailStatus.SENDING AND e.lastAttemptAt < :staleBefore AND e.attemptCount >= :maxAttempts")
    int failAbandonedMessagesAtAttemptLimit(
            @org.springframework.data.repository.query.Param("now") LocalDateTime now,
            @org.springframework.data.repository.query.Param("staleBefore") LocalDateTime staleBefore,
            @org.springframework.data.repository.query.Param("maxAttempts") int maxAttempts);

    Page<EmailMessage> findByUserId(Long userId, Pageable pageable);

    Page<EmailMessage> findByUserIdAndStatus(Long userId, EmailStatus status, Pageable pageable);

    Page<EmailMessage> findByUserIdAndEmailType(Long userId, EmailType emailType, Pageable pageable);

    Optional<EmailMessage> findByIdAndUserId(Long id, Long userId);

    Optional<EmailMessage> findByIdAndRelatedResourceTypeAndRelatedResourceId(Long id, String relatedResourceType, Long relatedResourceId);

    List<EmailMessage> findByRelatedResourceTypeAndRelatedResourceIdOrderByCreatedAtDescIdDesc(
            String relatedResourceType, Long relatedResourceId, Pageable pageable);

    Optional<EmailMessage> findByIdempotencyKey(String idempotencyKey);

    long countByUserIdAndStatus(Long userId, EmailStatus status);

    List<EmailMessage> findByStatusOrderByCreatedAtAsc(EmailStatus status, Pageable pageable);

    List<EmailMessage> findByRecipientEmailOrderByCreatedAtDesc(String recipientEmail);

    long countByStatus(EmailStatus status);

    long countByStatusIn(List<EmailStatus> statuses);

    List<EmailMessage> findByStatusInAndAttemptCountLessThan(List<EmailStatus> statuses, int maxAttempts, Pageable pageable);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT e FROM EmailMessage e WHERE ((e.status IN :statuses AND (e.nextAttemptAt IS NULL OR e.nextAttemptAt <= :now)) OR (e.status = com.hyrrapp.modules.email.entity.EmailStatus.SENDING AND e.lastAttemptAt < :staleBefore)) AND e.attemptCount < :maxAttempts ORDER BY e.createdAt ASC")
    List<EmailMessage> findReadyForDelivery(
            @org.springframework.data.repository.query.Param("statuses") List<EmailStatus> statuses,
            @org.springframework.data.repository.query.Param("maxAttempts") int maxAttempts,
            @org.springframework.data.repository.query.Param("now") LocalDateTime now,
            @org.springframework.data.repository.query.Param("staleBefore") LocalDateTime staleBefore,
            Pageable pageable);

    @org.springframework.data.jpa.repository.Query("SELECT e FROM EmailMessage e WHERE " +
            "(CAST(:search AS string) IS NULL OR :search = '' OR LOWER(e.recipientEmail) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) OR LOWER(e.subject) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')) OR (e.idempotencyKey IS NOT NULL AND LOWER(e.idempotencyKey) LIKE LOWER(CONCAT('%', CAST(:search AS string), '%')))) AND " +
            "(:emailType IS NULL OR e.emailType = :emailType) AND " +
            "(:status IS NULL OR e.status = :status) AND " +
            "(:relatedResourceType IS NULL OR e.relatedResourceType = :relatedResourceType)")
    Page<EmailMessage> filterNotifications(
            @org.springframework.data.repository.query.Param("search") String search,
            @org.springframework.data.repository.query.Param("emailType") EmailType emailType,
            @org.springframework.data.repository.query.Param("status") EmailStatus status,
            @org.springframework.data.repository.query.Param("relatedResourceType") String relatedResourceType,
            Pageable pageable);
}
