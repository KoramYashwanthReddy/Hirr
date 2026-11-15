package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingScheduledLockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingScheduledLockRepository extends JpaRepository<ProcessingScheduledLockEntity, Long> {

    Optional<ProcessingScheduledLockEntity> findByLockKey(String lockKey);

    List<ProcessingScheduledLockEntity> findAllByOrderByTaskNameAsc();
}

