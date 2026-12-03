package com.hyrrapp.common.iam.company;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IamM54AuditHistoryRepository extends JpaRepository<IamM54AuditHistoryEntity, Long> {
    Page<IamM54AuditHistoryEntity> findByTenantIdOrderByOccurredAtDescIdDesc(Long tenantId, Pageable pageable);
    List<IamM54AuditHistoryEntity> findTop15ByTenantIdOrderByOccurredAtDescIdDesc(Long tenantId);
}
