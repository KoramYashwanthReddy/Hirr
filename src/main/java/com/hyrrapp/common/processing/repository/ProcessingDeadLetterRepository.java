package com.hyrrapp.common.processing.repository;

import com.hyrrapp.common.processing.entity.ProcessingDeadLetterEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProcessingDeadLetterRepository extends JpaRepository<ProcessingDeadLetterEntity, Long> {

    Optional<ProcessingDeadLetterEntity> findByDlqId(String dlqId);

    List<ProcessingDeadLetterEntity> findByReplayStatusOrderByCreatedAtDesc(String replayStatus);

    List<ProcessingDeadLetterEntity> findAllByOrderByCreatedAtDesc();

    long countByReplayStatus(String replayStatus);
}

