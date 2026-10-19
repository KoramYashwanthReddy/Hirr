package com.hyrrapp.modules.billing.seat.repository;

import com.hyrrapp.modules.billing.seat.CompanySeatPolicyEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CompanySeatPolicyRepository extends JpaRepository<CompanySeatPolicyEntity, Long> {
    Optional<CompanySeatPolicyEntity> findByCompanyId(Long companyId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM CompanySeatPolicyEntity p WHERE p.company.id = :companyId")
    Optional<CompanySeatPolicyEntity> findByCompanyIdForUpdate(@Param("companyId") Long companyId);

    boolean existsByCompanyId(Long companyId);
}
