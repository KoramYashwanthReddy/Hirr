package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.CouponEntity;
import com.hyrrapp.modules.billing.entity.CouponStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CouponRepository extends JpaRepository<CouponEntity, Long> {

    Optional<CouponEntity> findByCodeIgnoreCase(String code);

    boolean existsByCodeIgnoreCase(String code);

    List<CouponEntity> findByStatus(CouponStatus status);

    Page<CouponEntity> findByStatus(CouponStatus status, Pageable pageable);

    Page<CouponEntity> findByCodeContainingIgnoreCase(String code, Pageable pageable);

    Page<CouponEntity> findByStatusAndCodeContainingIgnoreCase(CouponStatus status, String code, Pageable pageable);

    long countByStatus(CouponStatus status);

    @Query("SELECT c FROM CouponEntity c WHERE " +
           "(:status IS NULL OR c.status = :status) AND " +
           "(:search IS NULL OR " +
           " LOWER(c.code) LIKE :search OR " +
           " LOWER(c.name) LIKE :search)")
    Page<CouponEntity> findCouponsFiltered(
            @Param("status") CouponStatus status,
            @Param("search") String search,
            Pageable pageable
    );
}
