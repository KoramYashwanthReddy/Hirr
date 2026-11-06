package com.hyrrapp.modules.resumeintelligence.quota.repository;

import com.hyrrapp.modules.resumeintelligence.quota.entity.ResumeParsingQuotaAuditEventEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ResumeParsingQuotaAuditEventRepository extends JpaRepository<ResumeParsingQuotaAuditEventEntity, Long> {

    Page<ResumeParsingQuotaAuditEventEntity> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

    List<ResumeParsingQuotaAuditEventEntity> findByUserIdOrderByCreatedAtDesc(Long userId);
}

