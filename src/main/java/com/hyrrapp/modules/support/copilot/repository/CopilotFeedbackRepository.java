package com.hyrrapp.modules.support.copilot.repository;

import com.hyrrapp.modules.support.copilot.entity.CopilotFeedbackEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CopilotFeedbackRepository extends JpaRepository<CopilotFeedbackEntity, Long> {
    Optional<CopilotFeedbackEntity> findByFeedbackId(String feedbackId);
    List<CopilotFeedbackEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);
    List<CopilotFeedbackEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
    List<CopilotFeedbackEntity> findByTargetTypeAndTargetIdOrderByCreatedAtDesc(String targetType, String targetId);
}

