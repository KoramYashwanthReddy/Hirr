package com.hyrrapp.common.iam.repository;

import com.hyrrapp.common.iam.entity.StepUpAuthorizationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface StepUpAuthorizationRepository extends JpaRepository<StepUpAuthorizationEntity, String> {
    Optional<StepUpAuthorizationEntity> findByAuthToken(String authToken);
    List<StepUpAuthorizationEntity> findByUserIdAndOperationScope(Long userId, String operationScope);
}

