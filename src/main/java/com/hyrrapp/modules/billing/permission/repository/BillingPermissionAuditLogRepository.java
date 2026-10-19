package com.hyrrapp.modules.billing.permission.repository;

import com.hyrrapp.modules.billing.permission.BillingPermissionAuditLogEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BillingPermissionAuditLogRepository extends JpaRepository<BillingPermissionAuditLogEntity, Long> {

    List<BillingPermissionAuditLogEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<BillingPermissionAuditLogEntity> findByCompanyId(Long companyId, Pageable pageable);
}
