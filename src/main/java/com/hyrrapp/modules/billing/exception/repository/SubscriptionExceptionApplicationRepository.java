package com.hyrrapp.modules.billing.exception.repository;

import com.hyrrapp.modules.billing.exception.entity.SubscriptionExceptionApplicationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SubscriptionExceptionApplicationRepository extends JpaRepository<SubscriptionExceptionApplicationEntity, Long> {

    List<SubscriptionExceptionApplicationEntity> findByExceptionIdOrderByCreatedAtDesc(Long exceptionId);
}
