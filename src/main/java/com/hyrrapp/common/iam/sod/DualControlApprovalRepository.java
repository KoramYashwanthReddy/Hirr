package com.hyrrapp.common.iam.sod;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface DualControlApprovalRepository extends JpaRepository<DualControlApprovalEntity, Long> {
    List<DualControlApprovalEntity> findByRequestIdOrderByDecidedAtAscIdAsc(Long requestId);
    boolean existsByRequestIdAndApproverId(Long requestId, Long approverId);
    boolean existsByRequestIdAndCanonicalPersonKey(Long requestId, String canonicalPersonKey);
}
