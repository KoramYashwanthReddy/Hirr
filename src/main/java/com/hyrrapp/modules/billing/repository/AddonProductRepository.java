package com.hyrrapp.modules.billing.repository;

import com.hyrrapp.modules.billing.entity.AddonProductEntity;
import com.hyrrapp.modules.billing.entity.PlanAudience;
import com.hyrrapp.modules.billing.entity.PlanStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AddonProductRepository extends JpaRepository<AddonProductEntity, Long> {
    Optional<AddonProductEntity> findByCode(String code);
    Optional<AddonProductEntity> findByCodeIgnoreCase(String code);
    List<AddonProductEntity> findByAudience(PlanAudience audience);
    List<AddonProductEntity> findByAudienceAndStatus(PlanAudience audience, PlanStatus status);
    List<AddonProductEntity> findByStatus(PlanStatus status);
}
