package com.hyrrapp.common.iam.company;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface IamM54OrgUnitMemberRepository extends JpaRepository<IamM54OrgUnitMemberEntity, Long> {
    List<IamM54OrgUnitMemberEntity> findByOrgUnitIdOrderByIdAsc(Long orgUnitId);
    Optional<IamM54OrgUnitMemberEntity> findByOrgUnitIdAndPrincipalId(Long orgUnitId, Long principalId);
    long countByOrgUnitIdAndStatus(Long orgUnitId, String status);
}
