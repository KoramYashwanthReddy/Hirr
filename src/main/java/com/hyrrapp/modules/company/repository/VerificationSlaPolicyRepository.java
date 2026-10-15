package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationSlaPolicy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface VerificationSlaPolicyRepository extends JpaRepository<VerificationSlaPolicy, Long> {

    Optional<VerificationSlaPolicy> findByPolicyKey(String policyKey);

    Optional<VerificationSlaPolicy> findByTargetPriorityAndActiveTrue(String targetPriority);

    List<VerificationSlaPolicy> findAllByActiveTrueOrderByTargetDurationHoursAsc();
}
