package com.hyrrapp.common.iam.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface IamM54OrgUnitRepository extends JpaRepository<IamM54OrgUnitEntity, Long> {
    List<IamM54OrgUnitEntity> findByTenantIdOrderByIdAsc(Long tenantId);
}
