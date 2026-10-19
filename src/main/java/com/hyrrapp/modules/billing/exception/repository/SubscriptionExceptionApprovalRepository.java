package com.hyrrapp.modules.billing.exception.repository;

import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionApprovalEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionExceptionApprovalRepository extends JpaRepository<SubscriptionExceptionApprovalEntity, Long> {

    List<SubscriptionExceptionApprovalEntity> findByExceptionIdOrderByCreatedAtDesc(Long exceptionId);
}
