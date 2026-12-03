package com.hyrrapp.common.iam.pam;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrivilegedApprovalRepository extends JpaRepository<PrivilegedApprovalEntity, Long> {
    List<PrivilegedApprovalEntity> findBySessionIdOrderByDecidedAtAscIdAsc(Long sessionId);

    boolean existsBySessionIdAndApproverId(Long sessionId, Long approverId);
}
