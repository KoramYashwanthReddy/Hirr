package com.hyrrapp.common.policy.governance.repository;

import com.hyrrapp.common.policy.governance.entity.PolicyGovernanceDraftEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PolicyGovernanceDraftRepository extends JpaRepository<PolicyGovernanceDraftEntity, String> {
    List<PolicyGovernanceDraftEntity> findByCompanyIdOrderByUpdatedAtDescIdDesc(Long companyId);
}
