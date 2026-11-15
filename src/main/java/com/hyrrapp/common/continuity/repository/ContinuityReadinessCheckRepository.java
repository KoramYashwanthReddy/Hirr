package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityReadinessCheckEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityReadinessCheckRepository extends JpaRepository<ContinuityReadinessCheckEntity, Long> {

    Optional<ContinuityReadinessCheckEntity> findByCheckId(String checkId);

    Optional<ContinuityReadinessCheckEntity> findByCheckKey(String checkKey);

    List<ContinuityReadinessCheckEntity> findByStatusOrderByCheckIdAsc(String status);

    List<ContinuityReadinessCheckEntity> findAllByOrderByCheckIdAsc();
}
