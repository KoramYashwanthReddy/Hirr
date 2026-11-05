package com.hyrrapp.modules.search.zeroresult;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA Repository for Search Recovery Audits (HUSP Module 78).
 */
@Repository
public interface SearchRecoveryAuditRepository extends JpaRepository<SearchRecoveryAudit, Long> {

    List<SearchRecoveryAudit> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<SearchRecoveryAudit> findByCompanyIdOrderByCreatedAtDesc(Long companyId);
}

