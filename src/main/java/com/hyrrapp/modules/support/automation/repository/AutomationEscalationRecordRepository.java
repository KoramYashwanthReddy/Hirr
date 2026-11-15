package com.hyrrapp.modules.support.automation.repository;

import com.hyrrapp.modules.support.automation.entity.AutomationEscalationRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AutomationEscalationRecordRepository extends JpaRepository<AutomationEscalationRecordEntity, Long> {

    Optional<AutomationEscalationRecordEntity> findByTicketReferenceAndTriggerTypeAndTriggerEventId(
            String ticketReference, String triggerType, String triggerEventId);

    List<AutomationEscalationRecordEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    List<AutomationEscalationRecordEntity> findByCompanyIdOrderByCreatedAtDesc(String companyId);
}

