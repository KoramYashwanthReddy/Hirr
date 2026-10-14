package com.hyrrapp.modules.integration.versioning.repository;

import com.hyrrapp.modules.integration.versioning.entity.IntegrationConfigApproval;
import com.hyrrapp.modules.integration.versioning.model.ChangeApprovalStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationConfigApprovalRepository extends JpaRepository<IntegrationConfigApproval, Long> {

    List<IntegrationConfigApproval> findByConfigIdOrderByCreatedAtDesc(Long configId);

    Optional<IntegrationConfigApproval> findFirstByConfigIdOrderByCreatedAtDesc(Long configId);

    List<IntegrationConfigApproval> findByEnvironmentIdAndApprovalStatusOrderByCreatedAtDesc(Long environmentId, ChangeApprovalStatus status);

    List<IntegrationConfigApproval> findByInstanceIdOrderByCreatedAtDesc(Long instanceId);

    List<IntegrationConfigApproval> findByEnvironmentIdOrderByCreatedAtDesc(Long environmentId);

    long countByEnvironmentIdAndApprovalStatus(Long environmentId, ChangeApprovalStatus status);
}
