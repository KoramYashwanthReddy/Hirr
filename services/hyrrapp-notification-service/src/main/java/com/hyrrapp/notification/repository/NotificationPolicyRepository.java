package com.hyrrapp.notification.repository;

import com.hyrrapp.notification.entity.NotificationPolicy;
import com.hyrrapp.notification.entity.PolicyLifecycleStatus;
import com.hyrrapp.notification.entity.PolicyScopeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface NotificationPolicyRepository extends JpaRepository<NotificationPolicy, Long> {

    Optional<NotificationPolicy> findByPolicyKey(String policyKey);

    boolean existsByPolicyKey(String policyKey);

    List<NotificationPolicy> findByStatusOrderByPrecedenceDescPolicyKeyAsc(PolicyLifecycleStatus status);

    @Query("SELECT p FROM NotificationPolicy p WHERE " +
           "(:status IS NULL OR p.status = :status) AND " +
           "(:scopeType IS NULL OR p.scopeType = :scopeType) AND " +
           "(:tenantId IS NULL OR p.tenantId = :tenantId) AND " +
           "(:search IS NULL OR LOWER(p.policyKey) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(p.name) LIKE LOWER(CONCAT('%', :search, '%')))")
    Page<NotificationPolicy> searchPolicies(
            @Param("search") String search,
            @Param("status") PolicyLifecycleStatus status,
            @Param("scopeType") PolicyScopeType scopeType,
            @Param("tenantId") Long tenantId,
            Pageable pageable);
}

