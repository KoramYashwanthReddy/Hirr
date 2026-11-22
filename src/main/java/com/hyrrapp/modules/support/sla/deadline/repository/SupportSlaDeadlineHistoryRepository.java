package com.hyrrapp.modules.support.sla.deadline.repository;

import com.hyrrapp.modules.support.sla.deadline.entity.SupportSlaDeadlineHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportSlaDeadlineHistoryRepository extends JpaRepository<SupportSlaDeadlineHistoryEntity, String> {
    List<SupportSlaDeadlineHistoryEntity> findAllByDeadlineIdOrderByRecalculatedAtAsc(String deadlineId);
}
