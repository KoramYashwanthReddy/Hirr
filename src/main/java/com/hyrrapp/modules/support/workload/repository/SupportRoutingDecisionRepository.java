package com.hyrrapp.modules.support.workload.repository;

import com.hyrrapp.modules.support.workload.entity.SupportRoutingDecisionEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRoutingDecisionRepository extends JpaRepository<SupportRoutingDecisionEntity, Long> {

    Optional<SupportRoutingDecisionEntity> findByDecisionId(String decisionId);

    List<SupportRoutingDecisionEntity> findByTicketReferenceOrderByCreatedAtDesc(String ticketReference);

    List<SupportRoutingDecisionEntity> findByOutcomeOrderByCreatedAtDesc(String outcome, Pageable pageable);

    List<SupportRoutingDecisionEntity> findAllByOrderByCreatedAtDesc(Pageable pageable);
}

