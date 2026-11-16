package com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository;

import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketAllowedTransitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketAllowedTransitionRepository extends JpaRepository<TicketAllowedTransitionEntity, Long> {
    List<TicketAllowedTransitionEntity> findAllByOrderByTransitionKeyAsc();
    Optional<TicketAllowedTransitionEntity> findByTransitionKeyIgnoreCase(String transitionKey);
    boolean existsByTransitionKeyIgnoreCase(String transitionKey);
    boolean existsByFromStatusIgnoreCaseAndToStatusIgnoreCase(String fromStatus, String toStatus);
}
