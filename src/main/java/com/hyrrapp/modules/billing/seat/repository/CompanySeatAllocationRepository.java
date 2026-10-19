package com.hyrrapp.modules.billing.seat.repository;

import com.hyrrapp.modules.billing.seat.CompanySeatAllocationEntity;
import com.hyrrapp.modules.billing.seat.SeatAllocationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanySeatAllocationRepository extends JpaRepository<CompanySeatAllocationEntity, Long> {

    List<CompanySeatAllocationEntity> findByCompanyId(Long companyId);

    List<CompanySeatAllocationEntity> findByCompanyIdAndStatus(Long companyId, SeatAllocationStatus status);

    long countByCompanyIdAndStatus(Long companyId, SeatAllocationStatus status);

    Optional<CompanySeatAllocationEntity> findByCompanyIdAndUserIdAndStatus(Long companyId, Long userId, SeatAllocationStatus status);

    Optional<CompanySeatAllocationEntity> findByCompanyIdAndCompanyMemberIdAndStatus(Long companyId, Long companyMemberId, SeatAllocationStatus status);

    List<CompanySeatAllocationEntity> findByCompanyMemberId(Long companyMemberId);

    List<CompanySeatAllocationEntity> findByCompanyMemberIdAndStatus(Long companyMemberId, SeatAllocationStatus status);

    Optional<CompanySeatAllocationEntity> findByIdAndCompanyId(Long id, Long companyId);

    boolean existsByCompanyIdAndUserIdAndStatus(Long companyId, Long userId, SeatAllocationStatus status);

    boolean existsByCompanyIdAndCompanyMemberIdAndStatus(Long companyId, Long companyMemberId, SeatAllocationStatus status);

    @Query("SELECT COUNT(a) FROM CompanySeatAllocationEntity a WHERE a.company.id = :companyId AND a.status = 'ALLOCATED'")
    long countActiveAllocationsByCompanyId(@Param("companyId") Long companyId);
}
