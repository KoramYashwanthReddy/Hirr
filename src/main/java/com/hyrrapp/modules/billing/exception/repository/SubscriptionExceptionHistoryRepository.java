package com.hyrrapp.modules.billing.exception.repository;

import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionHistoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionExceptionHistoryRepository extends JpaRepository<SubscriptionExceptionHistoryEntity, Long> {

    List<SubscriptionExceptionHistoryEntity> findByExceptionIdOrderByCreatedAtDesc(Long exceptionId);
}
