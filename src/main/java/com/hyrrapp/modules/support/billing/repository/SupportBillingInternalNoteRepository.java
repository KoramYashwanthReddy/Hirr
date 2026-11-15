package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportBillingInternalNoteEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportBillingInternalNoteRepository extends JpaRepository<SupportBillingInternalNoteEntity, Long> {

    List<SupportBillingInternalNoteEntity> findByCaseIdOrderByCreatedAtDesc(Long caseId);

    long countByCaseId(Long caseId);
}

