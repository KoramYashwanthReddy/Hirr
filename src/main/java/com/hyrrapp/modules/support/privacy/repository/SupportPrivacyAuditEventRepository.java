package com.hyrrapp.modules.support.privacy.repository;

import com.hyrrapp.modules.support.privacy.entity.SupportPrivacyAuditEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportPrivacyAuditEventRepository extends JpaRepository<SupportPrivacyAuditEventEntity, Long> {

    List<SupportPrivacyAuditEventEntity> findByRequestIdOrderByCreatedAtDesc(String requestId);

    List<SupportPrivacyAuditEventEntity> findByCompanyScopeOrderByCreatedAtDesc(String companyScope);

    List<SupportPrivacyAuditEventEntity> findAllByOrderByCreatedAtDesc();
}

