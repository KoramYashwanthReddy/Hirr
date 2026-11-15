package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportTransactionInvestigationNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportTransactionInvestigationNoteRepository extends JpaRepository<SupportTransactionInvestigationNoteEntity, Long> {

    List<SupportTransactionInvestigationNoteEntity> findByInvestigationIdOrderByCreatedAtDesc(Long investigationId);

    long countByInvestigationId(Long investigationId);
}

