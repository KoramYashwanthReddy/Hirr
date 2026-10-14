package com.hyrrapp.modules.integration.communication;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.*;

public interface IntegrationDeliveryRepository extends JpaRepository<IntegrationDelivery, Long> {
    Page<IntegrationDelivery> findByIntegrationIdOrderByCreatedAtDesc(Long integrationId, Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from IntegrationDelivery d where d.id = :id")
    Optional<IntegrationDelivery> lockById(@Param("id") Long id);
    List<IntegrationDelivery> findTop20ByStatusInAndAvailableAtLessThanEqualOrderByAvailableAtAsc(Collection<DeliveryStatus> statuses, LocalDateTime now);
}
