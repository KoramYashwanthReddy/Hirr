package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationPolicyVersion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationPolicyVersionRepository extends JpaRepository<NotificationPolicyVersion, Long> {

    List<NotificationPolicyVersion> findByPolicyIdOrderByVersionNumberDesc(Long policyId);

    List<NotificationPolicyVersion> findByPolicyKeyOrderByVersionNumberDesc(String policyKey);

    Optional<NotificationPolicyVersion> findByPolicyIdAndVersionNumber(Long policyId, Integer versionNumber);

    Optional<NotificationPolicyVersion> findByPolicyKeyAndVersionNumber(String policyKey, Integer versionNumber);
}

