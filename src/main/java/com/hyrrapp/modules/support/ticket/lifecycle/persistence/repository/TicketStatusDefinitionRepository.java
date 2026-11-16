package com.hyrrapp.modules.support.ticket.lifecycle.persistence.repository;

import com.hyrrapp.modules.support.ticket.lifecycle.persistence.entity.TicketStatusDefinitionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TicketStatusDefinitionRepository extends JpaRepository<TicketStatusDefinitionEntity, Long> {
    List<TicketStatusDefinitionEntity> findAllByOrderByRankOrderAsc();
    Optional<TicketStatusDefinitionEntity> findByCodeIgnoreCase(String code);
    boolean existsByCodeIgnoreCase(String code);
}
