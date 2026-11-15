package com.hyrrapp.common.continuity.repository;

import com.hyrrapp.common.continuity.entity.ContinuityRecoveryObjectiveEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ContinuityRecoveryObjectiveRepository extends JpaRepository<ContinuityRecoveryObjectiveEntity, Long> {

    Optional<ContinuityRecoveryObjectiveEntity> findByObjectiveId(String objectiveId);

    Optional<ContinuityRecoveryObjectiveEntity> findByFunctionKey(String functionKey);

    List<ContinuityRecoveryObjectiveEntity> findByApprovalStatusOrderByObjectiveIdAsc(String approvalStatus);

    List<ContinuityRecoveryObjectiveEntity> findAllByOrderByObjectiveIdAsc();
}
