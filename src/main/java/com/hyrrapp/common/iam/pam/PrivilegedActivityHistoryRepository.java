package com.hyrrapp.common.iam.pam;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PrivilegedActivityHistoryRepository extends JpaRepository<PrivilegedActivityHistoryEntity, Long> {
    List<PrivilegedActivityHistoryEntity> findBySessionIdOrderByCreatedAtDescIdDesc(Long sessionId);
}
