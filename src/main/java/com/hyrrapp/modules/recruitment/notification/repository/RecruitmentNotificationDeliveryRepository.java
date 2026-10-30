package com.hyrrapp.modules.recruitment.notification.repository;

import com.hyrrapp.modules.recruitment.notification.entity.RecruitmentNotificationDelivery;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentNotificationDeliveryRepository extends JpaRepository<RecruitmentNotificationDelivery, Long> {

    Optional<RecruitmentNotificationDelivery> findByDeliveryRef(String deliveryRef);

    Optional<RecruitmentNotificationDelivery> findByIdempotencyKey(String idempotencyKey);

    boolean existsByIdempotencyKey(String idempotencyKey);

    List<RecruitmentNotificationDelivery> findByRecipientUserIdOrderByCreatedAtDesc(Long recipientUserId);

    Page<RecruitmentNotificationDelivery> findByTenantIdOrderByCreatedAtDesc(Long tenantId, Pageable pageable);

    Page<RecruitmentNotificationDelivery> findByTenantIdAndStatusOrderByCreatedAtDesc(Long tenantId, String status, Pageable pageable);

    List<RecruitmentNotificationDelivery> findByStatusAndNextRetryAtBefore(String status, LocalDateTime threshold);

    long countByTenantIdAndStatus(Long tenantId, String status);

    long countByStatus(String status);
}

