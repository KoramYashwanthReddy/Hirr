package com.hyrrapp.modules.support.security.operations.repository;

import com.hyrrapp.modules.support.security.operations.entity.SupportSecurityIncidentEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportSecurityIncidentRepository extends JpaRepository<SupportSecurityIncidentEntity, Long>,
        JpaSpecificationExecutor<SupportSecurityIncidentEntity> {

    Optional<SupportSecurityIncidentEntity> findByIncidentReference(String incidentReference);

    List<SupportSecurityIncidentEntity> findByStatus(String status);

    List<SupportSecurityIncidentEntity> findByCompanyId(Long companyId);

    List<SupportSecurityIncidentEntity> findBySeverity(String severity);
}

