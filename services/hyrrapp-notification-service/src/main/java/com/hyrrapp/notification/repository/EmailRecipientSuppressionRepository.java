package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.EmailRecipientSuppression;
import com.hyrrapp.notification.entity.EmailRecipientSuppression.SuppressionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface EmailRecipientSuppressionRepository extends JpaRepository<EmailRecipientSuppression, Long> {

    List<EmailRecipientSuppression> findByRecipientHashAndStatus(String recipientHash, SuppressionStatus status);

    List<EmailRecipientSuppression> findByRecipientHashOrderByCreatedAtDesc(String recipientHash);

    @Query("SELECT s FROM EmailRecipientSuppression s WHERE " +
           "(:status IS NULL OR s.status = :status) AND " +
           "(:tenantId IS NULL OR s.tenantId = :tenantId OR s.scopeType = com.hyrrapp.notification.entity.EmailRecipientSuppression$SuppressionScope.GLOBAL)")
    Page<EmailRecipientSuppression> filterSuppressions(
            @Param("status") SuppressionStatus status,
            @Param("tenantId") Long tenantId,
            Pageable pageable);

    long countByStatus(SuppressionStatus status);
}

