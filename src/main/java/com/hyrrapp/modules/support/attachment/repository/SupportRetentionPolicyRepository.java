package com.hyrrapp.modules.support.attachment.repository;

import com.hyrrapp.modules.support.attachment.entity.SupportRetentionPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportRetentionPolicyRepository extends JpaRepository<SupportRetentionPolicyEntity, Long> {

    Optional<SupportRetentionPolicyEntity> findByPolicyId(String policyId);

    List<SupportRetentionPolicyEntity> findByStatus(String status);

    List<SupportRetentionPolicyEntity> findByCompanyIdAndStatus(String companyId, String status);

    List<SupportRetentionPolicyEntity> findByScopeAndStatus(String scope, String status);
}
