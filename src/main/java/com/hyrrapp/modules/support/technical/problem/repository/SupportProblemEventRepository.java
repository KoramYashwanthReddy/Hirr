package com.hyrrapp.modules.support.technical.problem.repository;

import com.hyrrapp.modules.support.technical.problem.entity.SupportProblemEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportProblemEventRepository extends JpaRepository<SupportProblemEventEntity, Long> {

    List<SupportProblemEventEntity> findByProblemIdOrderByCreatedAtDesc(Long problemId);
}
