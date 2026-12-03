package com.hyrrapp.common.iam.jml;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JmlHistoryRepository extends JpaRepository<JmlHistoryEntity, Long> {
    List<JmlHistoryEntity> findByCaseIdOrderByCreatedAtDescIdDesc(Long caseId);
}
