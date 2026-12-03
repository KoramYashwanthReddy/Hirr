package com.hyrrapp.common.iam.jml;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JmlTaskRepository extends JpaRepository<JmlTaskEntity, Long> {
    List<JmlTaskEntity> findByCaseIdOrderByTaskOrderAscIdAsc(Long caseId);
}
