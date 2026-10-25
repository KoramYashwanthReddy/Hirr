package com.hyrrapp.governance.repository;

import com.hyrrapp.governance.model.GovernanceAuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface GovernanceAuditLogRepository extends JpaRepository<GovernanceAuditLog, Long>, JpaSpecificationExecutor<GovernanceAuditLog> {

    Optional<GovernanceAuditLog> findTopByOrderByTimestampDesc();

    Page<GovernanceAuditLog> findAllByOrderByTimestampDesc(Pageable pageable);

    List<GovernanceAuditLog> findAllByOrderByTimestampAsc();
}
