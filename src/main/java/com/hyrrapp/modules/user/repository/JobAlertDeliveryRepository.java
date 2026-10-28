package com.hyrrapp.modules.user.repository;

import com.hyrrapp.modules.user.entity.JobAlertDelivery;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface JobAlertDeliveryRepository extends JpaRepository<JobAlertDelivery, Long> {

    boolean existsByIdempotencyKey(String idempotencyKey);

    Optional<JobAlertDelivery> findByIdempotencyKey(String idempotencyKey);

    boolean existsByAlertIdAndJobId(Long alertId, Long jobId);
}
