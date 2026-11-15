package com.hyrrapp.modules.support.privacy.repository;

import com.hyrrapp.modules.support.privacy.entity.SupportPrivacyRetentionPolicyEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportPrivacyRetentionPolicyRepository extends JpaRepository<SupportPrivacyRetentionPolicyEntity, Long> {

    Optional<SupportPrivacyRetentionPolicyEntity> findByPolicyId(String policyId);

    List<SupportPrivacyRetentionPolicyEntity> findByCompanyScope(String companyScope);

    List<SupportPrivacyRetentionPolicyEntity> findByResourceCategory(String resourceCategory);

    List<SupportPrivacyRetentionPolicyEntity> findByCompanyScopeOrCompanyScope(String scope1, String scope2);
}

