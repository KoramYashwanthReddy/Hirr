package com.hyrrapp.modules.support.customer.feedback.repository;

import com.hyrrapp.modules.support.customer.feedback.entity.SupportTicketFeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SupportTicketFeedbackRepository extends JpaRepository<SupportTicketFeedbackEntity, Long> {
    Optional<SupportTicketFeedbackEntity> findByPublicReferenceIgnoreCase(String publicReference);
    Optional<SupportTicketFeedbackEntity> findByPublicReferenceIgnoreCaseAndIdempotencyKey(String publicReference, String idempotencyKey);
    boolean existsByPublicReferenceIgnoreCase(String publicReference);
}
