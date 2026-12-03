package com.hyrrapp.common.iam.temporal;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TemporalAccessHistoryRepository extends JpaRepository<TemporalAccessHistoryEntity, Long> {
    List<TemporalAccessHistoryEntity> findByTemporalAccessIdOrderByCreatedAtDescIdDesc(Long temporalAccessId);
}
